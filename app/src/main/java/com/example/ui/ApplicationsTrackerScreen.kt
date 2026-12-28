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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.FilterAltOff
import com.example.R
import com.example.data.ApplicationChannel
import com.example.data.ApplicationStage
import com.example.data.GmailHelper
import com.example.data.JobApplication
import com.example.ui.theme.AtelierAnimatedHeader
import com.example.ui.theme.AtelierEmptyStateCard
import com.example.ui.theme.AtelierErrorCard
import com.example.ui.theme.AtelierTrackerCardSkeleton
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicDataCard
import com.example.ui.theme.NeumorphicDialog
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSearchBar
import com.example.ui.theme.NeumorphicSegmentedControl
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme

private enum class TrackerStageFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    INTERVIEW("Interview"),
    OFFER("Offer"),
    CLOSED("Closed"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApplicationsTrackerScreen(
    applicationsState: DataUiState<List<JobApplication>>,
    candidateName: String,
    onCreateManualApplication: (
        jobTitle: String,
        companyName: String,
        channel: ApplicationChannel,
        stage: ApplicationStage,
        recipientEmail: String,
        recipientPhone: String,
        nextAction: String,
        notes: String,
        followUpDays: Int,
    ) -> Unit,
    onUpdateDetails: (
        appId: String,
        jobTitle: String,
        companyName: String,
        channel: ApplicationChannel,
        stage: ApplicationStage,
        recipientEmail: String,
        recipientPhone: String,
        nextAction: String,
        notes: String,
        followUpDueMs: Long,
    ) -> Unit,
    onQuickStageChange: (String, ApplicationStage) -> Unit,
    onRecordFollowUp: (JobApplication, String) -> Unit,
    onDeleteApplication: (String) -> Unit,
    onOpenLinkedVariant: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val context = LocalContext.current
    val nowMs = remember { System.currentTimeMillis() }

    var searchQuery by remember { mutableStateOf("") }
    var stageFilter by remember { mutableStateOf(TrackerStageFilter.ALL) }
    var channelFilter by remember { mutableStateOf<ApplicationChannel?>(null) }

    var showCreateSheet by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<JobApplication?>(null) }
    var pendingDeleteApp by remember { mutableStateOf<JobApplication?>(null) }

    val gmailInstalled = remember(context) { GmailHelper.installedGmailPackage(context) != null }
    val allApps = (applicationsState as? DataUiState.Success)?.data.orEmpty()

    val sentCount = allApps.size
    val interviewCount = allApps.count { it.stage == ApplicationStage.INTERVIEW.name }
    val offerCount = allApps.count { it.stage == ApplicationStage.OFFER.name }
    val dueApps = remember(allApps, nowMs) {
        allApps.filter { app ->
            val st = ApplicationStage.safeFrom(app.stage)
            st.isActive && app.followUpDueMs > 0L && app.followUpDueMs <= nowMs + GmailHelper.DAY_MS
        }.sortedBy { it.followUpDueMs }
    }

    val filteredApps = remember(allApps, searchQuery, stageFilter, channelFilter) {
        val q = searchQuery.trim().lowercase()
        allApps.filter { app ->
            val stage = ApplicationStage.safeFrom(app.stage)
            val channel = ApplicationChannel.safeFrom(app.channel)
            val matchesStage = when (stageFilter) {
                TrackerStageFilter.ALL -> true
                TrackerStageFilter.ACTIVE -> stage.isActive
                TrackerStageFilter.INTERVIEW -> stage == ApplicationStage.INTERVIEW
                TrackerStageFilter.OFFER -> stage == ApplicationStage.OFFER
                TrackerStageFilter.CLOSED -> !stage.isActive
            }
            val matchesChannel = channelFilter == null || channel == channelFilter
            val matchesQuery = q.isEmpty() ||
                app.jobTitle.lowercase().contains(q) ||
                app.companyName.lowercase().contains(q) ||
                app.recipientEmail.lowercase().contains(q) ||
                app.notes.lowercase().contains(q) ||
                app.nextAction.lowercase().contains(q)
            matchesStage && matchesChannel && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Full-bleed animated header with Gmail & Manual Log actions
        item {
            AtelierAnimatedHeader(
                eyebrow = if (gmailInstalled) "Gmail Connected" else "Email & Pipeline",
                title = "Applications",
                accentColor = if (gmailInstalled) palette.success else palette.primary,
                containerTint = if (gmailInstalled) palette.successContainer else palette.primaryContainer,
                actions = {
                    if (gmailInstalled) {
                        NeumorphicIconButton(
                            icon = Icons.Rounded.Mail,
                            contentDescription = "Open Gmail inbox",
                            tint = palette.primary,
                            onClick = {
                                if (!GmailHelper.openGmailApp(context)) {
                                    onNotify("Unable to open Gmail right now.")
                                }
                            },
                            testTag = "tracker_open_gmail_button",
                        )
                    }
                    NeumorphicIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Log application manually",
                        tint = palette.accent,
                        onClick = { showCreateSheet = true },
                        testTag = "tracker_add_application_button",
                    )
                },
            )
        }

        // Metrics Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeumorphicDataCard(
                    label = "Applied",
                    value = "$sentCount",
                    accentColor = palette.primary,
                    icon = Icons.Rounded.TrackChanges,
                    modifier = Modifier.weight(1f),
                )
                NeumorphicDataCard(
                    label = "Interviews",
                    value = "$interviewCount",
                    accentColor = palette.accent,
                    icon = Icons.Rounded.RecordVoiceOver,
                    modifier = Modifier.weight(1f),
                )
                NeumorphicDataCard(
                    label = "Offers",
                    value = "$offerCount",
                    accentColor = palette.success,
                    icon = Icons.Rounded.EmojiEvents,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Pipeline Breakdown Bar
        if (allApps.isNotEmpty()) {
            item {
                PipelineDistributionCard(
                    apps = allApps,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        // Follow-Ups Due Banner
        if (dueApps.isNotEmpty()) {
            val urgent = dueApps.first()
            item {
                NeumorphicCard(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeumorphicSurface(
                            cornerRadius = 14.dp,
                            elevation = 4.dp,
                            surfaceColor = palette.warningContainer,
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = palette.warning,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${dueApps.size} follow-up${if (dueApps.size == 1) "" else "s"} due",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "Next: ${urgent.jobTitle}" +
                                    (if (urgent.companyName.isNotBlank()) " • ${urgent.companyName}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        NeumorphicChip(
                            text = "Follow Up",
                            selected = true,
                            tint = palette.warning,
                            containerColor = palette.warningContainer,
                            leadingIcon = Icons.AutoMirrored.Rounded.Reply,
                            onClick = {
                                val draft = GmailHelper.buildFollowUpEmail(urgent, candidateName)
                                GmailHelper.sendPlainEmailViaGmail(
                                    context = context,
                                    recipientEmail = urgent.recipientEmail,
                                    subject = draft.subject,
                                    body = draft.body,
                                ).onSuccess { direct ->
                                    onRecordFollowUp(urgent, if (direct) "Gmail" else "Email")
                                }.onFailure { err ->
                                    onNotify(err.localizedMessage ?: "Failed to open email composer.")
                                }
                            },
                        )
                    }
                }
            }
        }

        // Search & Filters
        if (allApps.isNotEmpty()) {
            item {
                NeumorphicSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search role, company, email, notes…",
                    testTag = "tracker_search_input",
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
            item {
                NeumorphicSegmentedControl(
                    options = TrackerStageFilter.entries,
                    selectedOption = stageFilter,
                    onOptionSelected = { stageFilter = it },
                    labelForOption = { it.label },
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
            item {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NeumorphicChip(
                        text = "All Channels",
                        selected = channelFilter == null,
                        onClick = { channelFilter = null },
                    )
                    ApplicationChannel.entries.forEach { ch ->
                        NeumorphicChip(
                            text = ch.label,
                            selected = channelFilter == ch,
                            leadingIcon = channelIcon(ch),
                            onClick = {
                                channelFilter = if (channelFilter == ch) null else ch
                            },
                        )
                    }
                }
            }
        }

        // Content States
        when (applicationsState) {
            is DataUiState.Loading -> {
                items(3) {
                    AtelierTrackerCardSkeleton(
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            is DataUiState.Error -> {
                item {
                    AtelierErrorCard(
                        title = "Couldn't load applications",
                        message = applicationsState.message,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            is DataUiState.Success -> {
                if (allApps.isEmpty()) {
                    item {
                        AtelierEmptyStateCard(
                            title = "Track every application",
                            subtitle = "Apply via Gmail, WhatsApp, or the AI Agent to attach your PDF with certificates and track follow-ups automatically — or log roles manually.",
                            illustrationRes = R.drawable.img_tracker_sticker_1798360965311,
                            illustrationAspectRatio = 1f,
                            illustrationWidthFraction = 0.60f,
                            accentColor = palette.primary,
                            ctaText = "Log an Application",
                            ctaIcon = Icons.Rounded.Add,
                            onCtaClick = { showCreateSheet = true },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                } else if (filteredApps.isEmpty()) {
                    item {
                        AtelierEmptyStateCard(
                            title = "No matching applications",
                            subtitle = "Adjust your search, stage, or channel filters to view your full pipeline.",
                            icon = Icons.Rounded.FilterAltOff,
                            accentColor = palette.accent,
                            accentContainerColor = palette.accentContainer,
                            ctaText = "Reset Filters",
                            onCtaClick = {
                                searchQuery = ""
                                stageFilter = TrackerStageFilter.ALL
                                channelFilter = null
                            },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                } else {
                    items(filteredApps, key = { it.id }) { app ->
                        Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                            ApplicationTrackerCard(
                                app = app,
                                nowMs = nowMs,
                                onEdit = { editingApp = app },
                                onFollowUp = {
                                    val draft = GmailHelper.buildFollowUpEmail(app, candidateName)
                                    GmailHelper.sendPlainEmailViaGmail(
                                        context = context,
                                        recipientEmail = app.recipientEmail,
                                        subject = draft.subject,
                                        body = draft.body,
                                    ).onSuccess { direct ->
                                        onRecordFollowUp(app, if (direct) "Gmail" else "Email")
                                    }.onFailure { err ->
                                        onNotify(err.localizedMessage ?: "Failed to open email composer.")
                                    }
                                },
                                onThankYou = {
                                    val draft = GmailHelper.buildThankYouEmail(app, candidateName)
                                    GmailHelper.sendPlainEmailViaGmail(
                                        context = context,
                                        recipientEmail = app.recipientEmail,
                                        subject = draft.subject,
                                        body = draft.body,
                                    ).onSuccess { direct ->
                                        onNotify(if (direct) "Opened thank-you draft in Gmail" else "Opened email app")
                                    }.onFailure { err ->
                                        onNotify(err.localizedMessage ?: "Failed to open email composer.")
                                    }
                                },
                                onOpenVariant = if (app.variantId.isNotBlank()) {
                                    { onOpenLinkedVariant(app.variantId) }
                                } else null,
                                onQuickStageChange = { next -> onQuickStageChange(app.id, next) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        ApplicationEditorSheet(
            initial = null,
            onSave = { title, company, channel, stage, email, phone, nextAction, notes, followUpDays, _ ->
                onCreateManualApplication(title, company, channel, stage, email, phone, nextAction, notes, followUpDays)
                showCreateSheet = false
            },
            onDelete = null,
            onDismiss = { showCreateSheet = false },
        )
    }

    editingApp?.let { target ->
        ApplicationEditorSheet(
            initial = target,
            onSave = { title, company, channel, stage, email, phone, nextAction, notes, _, customDueMs ->
                onUpdateDetails(
                    target.id,
                    title,
                    company,
                    channel,
                    stage,
                    email,
                    phone,
                    nextAction,
                    notes,
                    customDueMs,
                )
                editingApp = null
            },
            onDelete = {
                editingApp = null
                pendingDeleteApp = target
            },
            onDismiss = { editingApp = null },
        )
    }

    pendingDeleteApp?.let { appToDelete ->
        NeumorphicDialog(
            title = "Remove Application?",
            message = "Remove \"${appToDelete.jobTitle}\" from your tracker? Your tailored CV variant stays safely saved.",
            confirmText = "Remove",
            destructive = true,
            onConfirm = {
                onDeleteApplication(appToDelete.id)
                pendingDeleteApp = null
            },
            onDismiss = { pendingDeleteApp = null },
        )
    }
}

@Composable
private fun PipelineDistributionCard(
    apps: List<JobApplication>,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    val total = apps.size.coerceAtLeast(1).toFloat()
    val segments = listOf(
        Triple("Sent", apps.count { it.stage == ApplicationStage.SENT.name }, palette.primary),
        Triple("Screen", apps.count { it.stage == ApplicationStage.SCREENING.name }, palette.accent),
        Triple("Interview", apps.count { it.stage == ApplicationStage.INTERVIEW.name }, palette.warning),
        Triple("Offer", apps.count { it.stage == ApplicationStage.OFFER.name }, palette.success),
        Triple("Closed", apps.count {
            it.stage == ApplicationStage.REJECTED.name || it.stage == ApplicationStage.WITHDRAWN.name
        }, palette.textTertiary),
    )
    val responses = apps.count {
        it.stage == ApplicationStage.SCREENING.name ||
            it.stage == ApplicationStage.INTERVIEW.name ||
            it.stage == ApplicationStage.OFFER.name
    }
    val responseRate = ((responses / total) * 100f).toInt().coerceIn(0, 100)

    NeumorphicCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Pipeline Funnel",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
            )
            Text(
                text = "$responseRate% response rate",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                color = if (responseRate > 0) palette.success else palette.textTertiary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.surfaceRecessed),
        ) {
            segments.forEach { (_, count, color) ->
                if (count > 0) {
                    Box(
                        modifier = Modifier
                            .weight(count.toFloat())
                            .fillMaxHeight()
                            .background(color),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            segments.forEach { (label, count, color) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = color,
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApplicationTrackerCard(
    app: JobApplication,
    nowMs: Long,
    onEdit: () -> Unit,
    onFollowUp: () -> Unit,
    onThankYou: () -> Unit,
    onOpenVariant: (() -> Unit)?,
    onQuickStageChange: (ApplicationStage) -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val stage = ApplicationStage.safeFrom(app.stage)
    val channel = ApplicationChannel.safeFrom(app.channel)
    val (stageFg, stageBg) = stageColors(stage)
    val appliedText = remember(app.appliedAtMs, nowMs) {
        GmailHelper.formatRelativeDate(app.appliedAtMs, nowMs)
    }
    val isDue = stage.isActive && app.followUpDueMs > 0L && app.followUpDueMs <= nowMs + GmailHelper.DAY_MS
    val followUpLabel = when {
        !stage.isActive || app.followUpDueMs == 0L -> null
        app.followUpDueMs < nowMs -> "Follow-up overdue"
        else -> "Follow up ${GmailHelper.formatRelativeDate(app.followUpDueMs, nowMs).lowercase()}"
    }

    NeumorphicCard(
        onClick = onEdit,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = app.jobTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (app.companyName.isNotBlank()) {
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
                            text = app.companyName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Applied $appliedText" +
                        (if (app.followUpCount > 0L) "  •  ${app.followUpCount} follow-up${if (app.followUpCount == 1L) "" else "s"}" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                )
            }
            NeumorphicIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = "Edit tracked application",
                onClick = onEdit,
            )
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NeumorphicChip(
                text = stage.label,
                selected = true,
                tint = stageFg,
                containerColor = stageBg,
                onClick = {
                    val next = when (stage) {
                        ApplicationStage.SENT -> ApplicationStage.SCREENING
                        ApplicationStage.SCREENING -> ApplicationStage.INTERVIEW
                        ApplicationStage.INTERVIEW -> ApplicationStage.OFFER
                        ApplicationStage.OFFER -> ApplicationStage.OFFER
                        ApplicationStage.REJECTED -> ApplicationStage.SENT
                        ApplicationStage.WITHDRAWN -> ApplicationStage.SENT
                    }
                    if (next != stage) onQuickStageChange(next)
                },
            )
            NeumorphicChip(
                text = channel.label,
                leadingIcon = channelIcon(channel),
            )
            if (app.atsMatchScore > 0L) {
                NeumorphicChip(
                    text = "${app.atsMatchScore}% match",
                    tint = if (app.atsMatchScore >= 80L) palette.success else palette.accent,
                )
            }
            if (followUpLabel != null) {
                NeumorphicChip(
                    text = followUpLabel,
                    selected = isDue,
                    tint = if (isDue) palette.warning else palette.textSecondary,
                    containerColor = if (isDue) palette.warningContainer else palette.surfaceRecessed,
                    leadingIcon = Icons.Rounded.Schedule,
                )
            }
        }

        if (app.recipientEmail.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AlternateEmail,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = app.recipientEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (app.nextAction.isNotBlank() || app.notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            NeumorphicSurface(
                recessed = true,
                cornerRadius = 12.dp,
                surfaceColor = palette.surfaceRecessed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (app.nextAction.isNotBlank()) {
                        Text(
                            text = app.nextAction,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (app.notes.isNotBlank()) {
                        Text(
                            text = app.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (stage.isActive) {
                NeumorphicChip(
                    text = "Follow Up",
                    selected = isDue,
                    tint = if (isDue) palette.warning else palette.primary,
                    containerColor = if (isDue) palette.warningContainer else palette.primaryContainer,
                    leadingIcon = Icons.AutoMirrored.Rounded.Reply,
                    onClick = onFollowUp,
                )
            }
            if (stage == ApplicationStage.INTERVIEW || stage == ApplicationStage.OFFER) {
                NeumorphicChip(
                    text = "Thank You",
                    selected = true,
                    tint = palette.accent,
                    containerColor = palette.accentContainer,
                    leadingIcon = Icons.Rounded.Favorite,
                    onClick = onThankYou,
                )
            }
            if (onOpenVariant != null) {
                NeumorphicChip(
                    text = "Open CV",
                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = onOpenVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ApplicationEditorSheet(
    initial: JobApplication?,
    onSave: (
        jobTitle: String,
        companyName: String,
        channel: ApplicationChannel,
        stage: ApplicationStage,
        recipientEmail: String,
        recipientPhone: String,
        nextAction: String,
        notes: String,
        followUpDays: Int,
        customDueMs: Long,
    ) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var jobTitle by remember(initial?.id) { mutableStateOf(initial?.jobTitle.orEmpty()) }
    var companyName by remember(initial?.id) { mutableStateOf(initial?.companyName.orEmpty()) }
    var channel by remember(initial?.id) {
        mutableStateOf(ApplicationChannel.safeFrom(initial?.channel))
    }
    var stage by remember(initial?.id) {
        mutableStateOf(ApplicationStage.safeFrom(initial?.stage))
    }
    var email by remember(initial?.id) { mutableStateOf(initial?.recipientEmail.orEmpty()) }
    var phone by remember(initial?.id) { mutableStateOf(initial?.recipientPhone.orEmpty()) }
    var nextAction by remember(initial?.id) { mutableStateOf(initial?.nextAction.orEmpty()) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var dueMs by remember(initial?.id) {
        mutableLongStateOf(initial?.followUpDueMs ?: (System.currentTimeMillis() + 5L * GmailHelper.DAY_MS))
    }
    var selectedDays by remember { mutableStateOf(5) }

    val emailInvalid = email.isNotBlank() && !GmailHelper.isValidEmail(email)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (initial == null) "Log Application" else "Edit Application",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
                if (onDelete != null) {
                    NeumorphicIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove application",
                        tint = palette.error,
                        onClick = onDelete,
                    )
                }
            }

            NeumorphicTextField(
                value = jobTitle,
                onValueChange = { jobTitle = it },
                label = "Job Title",
                placeholder = "e.g. Senior Android Engineer",
                testTag = "tracker_editor_title",
            )
            NeumorphicTextField(
                value = companyName,
                onValueChange = { companyName = it },
                label = "Company",
                placeholder = "e.g. Monzo",
                testTag = "tracker_editor_company",
            )

            Text(
                text = "Channel",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ApplicationChannel.entries.forEach { ch ->
                    NeumorphicChip(
                        text = ch.label,
                        selected = channel == ch,
                        leadingIcon = channelIcon(ch),
                        onClick = { channel = ch },
                    )
                }
            }

            Text(
                text = "Stage",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ApplicationStage.entries.forEach { st ->
                    val (fg, bg) = stageColors(st)
                    NeumorphicChip(
                        text = st.label,
                        selected = stage == st,
                        tint = fg,
                        containerColor = bg,
                        onClick = { stage = st },
                    )
                }
            }

            NeumorphicTextField(
                value = email,
                onValueChange = { email = it },
                label = "Recruiter Email (Optional)",
                placeholder = "hr@company.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            if (emailInvalid) {
                Text(
                    text = "Enter a valid email address.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.error,
                )
            }
            NeumorphicTextField(
                value = phone,
                onValueChange = { phone = it },
                label = "Phone / WhatsApp (Optional)",
                placeholder = "+44 7700 900000",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )

            Text(
                text = "Follow-up Reminder",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(2 to "+2d", 5 to "+5d", 7 to "+7d", 14 to "+14d", 0 to "None").forEach { (days, label) ->
                    val active = if (days == 0) dueMs == 0L else selectedDays == days && dueMs > 0L
                    NeumorphicChip(
                        text = label,
                        selected = active,
                        onClick = {
                            selectedDays = days
                            dueMs = if (days == 0) 0L else System.currentTimeMillis() + days * GmailHelper.DAY_MS
                        },
                    )
                }
            }

            NeumorphicTextField(
                value = nextAction,
                onValueChange = { nextAction = it },
                label = "Next Step / Interview Date",
                placeholder = "e.g. Technical screen Tue 10am",
            )
            NeumorphicTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Notes (Salary, Links, Contacts)",
                placeholder = "Add interview prep notes or posting link…",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
            )

            Spacer(Modifier.height(4.dp))
            NeumorphicButton(
                text = if (initial == null) "Save to Tracker" else "Save Changes",
                enabled = jobTitle.isNotBlank() && !emailInvalid,
                onClick = {
                    onSave(
                        jobTitle.trim(),
                        companyName.trim(),
                        channel,
                        stage,
                        email.trim(),
                        phone.trim(),
                        nextAction.trim(),
                        notes.trim(),
                        selectedDays,
                        dueMs,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun channelIcon(channel: ApplicationChannel) = when (channel) {
    ApplicationChannel.GMAIL -> Icons.Rounded.Mail
    ApplicationChannel.EMAIL -> Icons.Rounded.AlternateEmail
    ApplicationChannel.WHATSAPP -> Icons.Rounded.Forum
    ApplicationChannel.PORTAL -> Icons.Rounded.Language
}

@Composable
private fun stageColors(stage: ApplicationStage): Pair<Color, Color> {
    val palette = NeumorphicTheme.palette
    return when (stage) {
        ApplicationStage.SENT -> palette.primary to palette.primaryContainer
        ApplicationStage.SCREENING -> palette.accent to palette.accentContainer
        ApplicationStage.INTERVIEW -> palette.warning to palette.warningContainer
        ApplicationStage.OFFER -> palette.success to palette.successContainer
        ApplicationStage.REJECTED -> palette.error to palette.errorContainer
        ApplicationStage.WITHDRAWN -> palette.textSecondary to palette.surfaceRecessed
    }
}
