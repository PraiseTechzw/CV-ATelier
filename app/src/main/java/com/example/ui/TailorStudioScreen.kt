package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.platform.LocalClipboardManager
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
import com.example.data.TailorTone
import com.example.data.WhatsAppChannelHelper
import com.example.ui.theme.AtelierAgentStage
import com.example.ui.theme.AtelierAnimatedHeader
import com.example.ui.theme.AtelierEmptyStateCard
import com.example.ui.theme.AtelierErrorCard
import com.example.ui.theme.AtelierTailorForgeStage
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicSegmentedControl
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme

@Composable
fun TailorStudioScreen(
    cvsState: DataUiState<List<BaseCv>>,
    preselectedCvId: String?,
    tailorState: TailorGenerationState,
    onGenerate: (BaseCv, String, String, String, TailorTone) -> Unit,
    onNavigateToUpload: () -> Unit,
    onVariantCreated: (String) -> Unit,
    onResetTailorState: () -> Unit,
    sharedJobText: String? = null,
    onConsumeSharedJobText: () -> Unit = {},
    onOpenWhatsAppChannels: () -> Unit = {},
    agentState: AgentRunState = AgentRunState.Idle,
    onRunAgent: (BaseCv, String, String, String, TailorTone) -> Unit = { _, _, _, _, _ -> },
    onResetAgentState: () -> Unit = {},
) {
    val palette = NeumorphicTheme.palette
    val clipboard = LocalClipboardManager.current
    val cvs = (cvsState as? DataUiState.Success)?.data.orEmpty()

    var selectedCvId by remember(preselectedCvId, cvs) {
        mutableStateOf(
            when {
                preselectedCvId != null && cvs.any { it.id == preselectedCvId } -> preselectedCvId
                else -> cvs.firstOrNull()?.id
            },
        )
    }
    var jobTitle by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var jobDescription by remember { mutableStateOf("") }
    var tone by remember { mutableStateOf(TailorTone.EXECUTIVE) }
    var importNotice by remember { mutableStateOf<String?>(null) }

    fun applySmartJobImport(raw: String) {
        val parsed = WhatsAppChannelHelper.parseWhatsAppJobPost(raw)
        jobDescription = parsed.cleanedDescription
        if (parsed.jobTitle.isNotBlank()) jobTitle = parsed.jobTitle
        if (parsed.companyName.isNotBlank()) companyName = parsed.companyName
        importNotice = buildString {
            append("Imported & cleaned job post")
            if (parsed.jobTitle.isNotBlank()) append(" • Role detected")
            if (parsed.companyName.isNotBlank()) append(" • Company detected")
        }
    }

    LaunchedEffect(sharedJobText) {
        if (!sharedJobText.isNullOrBlank()) {
            applySmartJobImport(sharedJobText)
            onConsumeSharedJobText()
        }
    }

    val selectedCv = cvs.firstOrNull { it.id == selectedCvId }

    LaunchedEffect(tailorState) {
        if (tailorState is TailorGenerationState.Success) {
            val id = tailorState.variantId
            onResetTailorState()
            jobTitle = ""
            companyName = ""
            jobDescription = ""
            onVariantCreated(id)
        }
    }

    val isGenerating = tailorState is TailorGenerationState.Generating
    val isAgentRunning = agentState is AgentRunState.Running
    val isBusy = isGenerating || isAgentRunning
    val tailorStickerPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.cv_tailor_sticker_1798146366901)
    } else null
    val emptyStickerPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.cv_empty_vault_1798145268196)
    } else null

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val stickerScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isGenerating) 1.07f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isGenerating) 750 else 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sticker_scale",
    )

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
                eyebrow = "AI Resume Studio",
                title = "Tailor Your CV",
                accentColor = palette.accent,
                containerTint = palette.accentContainer,
                stickerRes = R.drawable.cv_tailor_sticker_1798146366901,
                stickerContentDescription = "3D AI CV tailoring pen sticker",
            )
        }

        if (cvs.isEmpty()) {
            item {
                AtelierEmptyStateCard(
                    title = "Upload a Base CV first",
                    subtitle = "Save your master PDF in the Vault once, then paste any job description here to craft tailored variants or launch the AI Agent.",
                    illustrationRes = R.drawable.cv_empty_vault_1798145268196,
                    illustrationAspectRatio = 4f / 3f,
                    illustrationWidthFraction = 0.78f,
                    accentColor = palette.accent,
                    ctaText = "Go to CV Vault",
                    ctaIcon = Icons.Rounded.FolderCopy,
                    onCtaClick = onNavigateToUpload,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
            return@LazyColumn
        }

        // Step 1: Select Base CV
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 20.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "1. Choose Base CV",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textSecondary,
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(cvs, key = { it.id }) { cv ->
                        val selected = cv.id == selectedCvId
                        NeumorphicSurface(
                            recessed = selected,
                            cornerRadius = 18.dp,
                            elevation = 5.dp,
                            surfaceColor = if (selected) palette.primaryContainer else palette.surfaceRaised,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { selectedCvId = cv.id },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = if (selected) palette.primary else palette.textTertiary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = cv.title,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (selected) palette.primary else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${cv.detectedSkills.size} skills • ${cv.pageCount} pg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textTertiary,
                                    )
                                }
                            }
                        }
                    }
                }
                if (selectedCv != null && selectedCv.pageCount > 1L) {
                    NeumorphicSurface(
                        recessed = true,
                        cornerRadius = 14.dp,
                        surfaceColor = palette.successContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = palette.success,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${selectedCv.pageCount}-page PDF detected — AI keeps certifications, languages, awards, references & auto-attaches certificate pages.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.success,
                            )
                        }
                    }
                }
            }
        }

        // Step 2: Job Target Details
        item {
            NeumorphicCard(
                modifier = Modifier.padding(horizontal = 18.dp),
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkOutline,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "2. Target Role Details",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textSecondary,
                            )
                        }
                        NeumorphicChip(
                            text = "Paste Post",
                            selected = true,
                            leadingIcon = Icons.Rounded.ContentPaste,
                            onClick = {
                                val raw = clipboard.getText()?.text?.trim().orEmpty()
                                if (raw.isNotBlank()) applySmartJobImport(raw)
                            },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeumorphicChip(
                            text = "WhatsApp Channels",
                            selected = true,
                            tint = palette.success,
                            containerColor = palette.successContainer,
                            leadingIcon = Icons.Rounded.Campaign,
                            onClick = onOpenWhatsAppChannels,
                        )
                    }
                    if (importNotice != null) {
                        Text(
                            text = importNotice.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.success,
                        )
                    }
                    NeumorphicTextField(
                        value = jobTitle,
                        onValueChange = { jobTitle = it },
                        label = "Job Title *",
                        placeholder = "e.g. Senior Kotlin Engineer",
                        leadingIcon = Icons.Rounded.WorkOutline,
                        testTag = "tailor_job_title_input",
                    )
                    NeumorphicTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = "Company (optional)",
                        placeholder = "e.g. Stripe, Monzo, Spotify",
                        leadingIcon = Icons.Rounded.Business,
                        testTag = "tailor_company_input",
                    )
                    NeumorphicTextField(
                        value = jobDescription,
                        onValueChange = { jobDescription = it },
                        label = "Job Description *",
                        placeholder = "Paste the full job listing, responsibilities, and required qualifications here…",
                        leadingIcon = Icons.Rounded.Description,
                        singleLine = false,
                        minLines = 6,
                        maxLines = 12,
                        testTag = "tailor_jd_input",
                    )
                }
            }
        }

        // Step 3: Writing Tone
        item {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "3. Tailoring Tone",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textSecondary,
                    )
                }
                NeumorphicSegmentedControl(
                    options = TailorTone.entries,
                    selectedOption = tone,
                    onOptionSelected = { tone = it },
                    labelForOption = { it.label },
                )
                Text(
                    text = tone.guidance,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textTertiary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        // Generation Progress / Error
        if (tailorState is TailorGenerationState.Generating) {
            item {
                AtelierTailorForgeStage(
                    jobTitle = jobTitle,
                    charsReceived = tailorState.charsReceived,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        if (tailorState is TailorGenerationState.Error) {
            item {
                AtelierErrorCard(
                    title = "Tailoring interrupted",
                    message = tailorState.message,
                    onRetry = if (selectedCv != null && jobTitle.isNotBlank() && jobDescription.trim().length >= 20) {
                        {
                            onResetTailorState()
                            onGenerate(selectedCv, jobTitle, companyName, jobDescription, tone)
                        }
                    } else null,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        if (agentState is AgentRunState.Running) {
            item {
                AtelierAgentStage(
                    stepIndex = agentState.stepIndex,
                    totalSteps = agentState.totalSteps,
                    stepLabel = agentState.stepLabel,
                    agentStickerRes = R.drawable.img_agent_sticker_1798360966659,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        if (agentState is AgentRunState.Error) {
            item {
                AtelierErrorCard(
                    title = "Agent paused",
                    message = agentState.message,
                    onRetry = if (selectedCv != null && jobTitle.isNotBlank() && jobDescription.trim().length >= 20) {
                        {
                            onResetAgentState()
                            onRunAgent(selectedCv, jobTitle, companyName, jobDescription, tone)
                        }
                    } else null,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        // Primary CTAs: Autonomous Agent Packet & Standard Variant
        item {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeumorphicButton(
                    text = if (isAgentRunning) "Agent Preparing Packet…" else "Run AI Application Agent",
                    leadingIcon = Icons.Rounded.RocketLaunch,
                    loading = isAgentRunning,
                    enabled = !isBusy && selectedCv != null && jobTitle.isNotBlank() && jobDescription.trim().length >= 20,
                    testTag = "run_ai_agent_button",
                    onClick = {
                        val cv = selectedCv ?: return@NeumorphicButton
                        onResetTailorState()
                        onResetAgentState()
                        onRunAgent(cv, jobTitle, companyName, jobDescription, tone)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Agent tailors your full CV, preserves certificate pages, drafts your Gmail & WhatsApp messages, and prepares interview questions for your approval.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                NeumorphicButton(
                    text = if (isGenerating) "Tailoring CV…" else "Tailor Variant Only",
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    accentStyle = false,
                    loading = isGenerating,
                    enabled = !isBusy && selectedCv != null && jobTitle.isNotBlank() && jobDescription.trim().length >= 20,
                    testTag = "generate_variant_button",
                    onClick = {
                        val cv = selectedCv ?: return@NeumorphicButton
                        onResetAgentState()
                        onGenerate(cv, jobTitle, companyName, jobDescription, tone)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
