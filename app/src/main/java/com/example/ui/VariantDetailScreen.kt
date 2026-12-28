package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ApplicationChannel
import com.example.data.ApplicationStage
import com.example.data.CertificateAttachmentsStore
import com.example.data.CvVariant
import com.example.data.ExperienceRole
import com.example.data.ExtraCertificateFile
import com.example.data.GmailHelper
import com.example.data.JobApplication
import com.example.data.PdfStorageManager
import com.example.data.VariantStatus
import com.example.data.WhatsAppChannelHelper
import com.example.ui.theme.AtelierErrorCard
import com.example.ui.theme.AtelierPdfExportBanner
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.LoraSerifFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicDialog
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicProgressIndicator
import com.example.ui.theme.NeumorphicSegmentedControl
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme
import kotlinx.coroutines.launch

private enum class VariantDetailTab(val label: String) {
    PREVIEW("Preview"),
    EDIT("Edit"),
    JOB_DESC("Job Info"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariantDetailScreen(
    variant: CvVariant,
    pdfManager: PdfStorageManager,
    onBack: () -> Unit,
    onSaveChanges: (
        jobTitle: String,
        companyName: String,
        contactHeader: String,
        headline: String,
        summary: String,
        skills: List<String>,
        roles: List<ExperienceRole>,
        education: String,
        projects: String,
        certifications: String,
        languages: String,
        awards: String,
        references: String,
        notes: String,
        status: VariantStatus,
    ) -> Unit,
    onStatusChange: (VariantStatus) -> Unit,
    onDuplicate: () -> Unit = {},
    onDelete: () -> Unit,
    sourcePdfPath: String = "",
    sourcePageCount: Int = 0,
    certStore: CertificateAttachmentsStore? = null,
    onUpdateAttachedPages: (List<Int>) -> Unit = {},
    coverEmailState: CoverEmailState = CoverEmailState.Idle,
    linkedApplication: JobApplication? = null,
    onDraftCoverEmail: (String) -> Unit = {},
    onResetCoverEmail: () -> Unit = {},
    onLogApplication: (
        recipientEmail: String,
        subject: String,
        coverMessage: String,
        followUpDays: Int,
        channel: ApplicationChannel,
    ) -> Unit = { _, _, _, _, _ -> },
    onOpenTracker: () -> Unit = {},
) {
    BackHandler { onBack() }

    val palette = NeumorphicTheme.palette
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(VariantDetailTab.PREVIEW) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showGmailSheet by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var pendingSaveFile by remember { mutableStateOf<java.io.File?>(null) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { destUri ->
        val src = pendingSaveFile
        pendingSaveFile = null
        if (destUri != null && src != null) {
            scope.launch {
                pdfManager.exportPdfCopyToUri(src, destUri)
                    .onSuccess { exportMessage = "Saved PDF copy to device" }
                    .onFailure { err ->
                        exportError = err.localizedMessage ?: "Failed to save PDF copy."
                    }
            }
        }
    }

    var extraCertFiles by remember(variant.id, certStore) {
        mutableStateOf(certStore?.listAttachments(variant.id).orEmpty())
    }
    val extraCertPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val store = certStore ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                store.importCertificateUri(variant.id, uri)
                    .onSuccess {
                        extraCertFiles = store.listAttachments(variant.id)
                        exportMessage = "Attached \"${it.displayName}\" — merged on export"
                    }
                    .onFailure { err ->
                        exportError = err.localizedMessage ?: "Could not attach certificate file."
                    }
            }
        }
    }

    val attachedPageIndices = remember(variant.attachedPageIndices) {
        variant.attachedPageIndices.map { it.toInt() }.filter { it >= 0 }.distinct().sorted()
    }
    val extraFileList = remember(extraCertFiles) { extraCertFiles.map { it.file } }

    // Editable state synced from variant
    var editJobTitle by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.jobTitle) }
    var editCompany by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.companyName) }
    var editContact by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.contactHeader) }
    var editHeadline by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredHeadline) }
    var editSummary by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredSummary) }
    var editSkillsText by remember(variant.id, variant.updatedAt) {
        mutableStateOf(variant.tailoredSkills.joinToString(", "))
    }
    var editEducation by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredEducation) }
    var editProjects by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredProjects) }
    var editCertifications by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredCertifications) }
    var editLanguages by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredLanguages) }
    var editAwards by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredAwards) }
    var editReferences by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailoredReferences) }
    var editNotes by remember(variant.id, variant.updatedAt) { mutableStateOf(variant.tailorNotes) }
    var editStatus by remember(variant.id, variant.updatedAt) {
        mutableStateOf(VariantStatus.safeFrom(variant.status))
    }
    var editRoles by remember(variant.id, variant.updatedAt) {
        mutableStateOf(variant.tailoredExperience.map { ExperienceRole.decode(it) })
    }

    val score = variant.atsMatchScore.toInt().coerceIn(0, 100)
    val scoreColor = when {
        score >= 80 -> palette.success
        score >= 60 -> palette.accent
        else -> palette.warning
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NeumorphicIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                testTag = "variant_back_button",
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = variant.jobTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                if (variant.companyName.isNotBlank()) {
                    Text(
                        text = variant.companyName,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primary,
                        maxLines = 1,
                    )
                }
            }
            NeumorphicIconButton(
                icon = Icons.Rounded.ContentCopy,
                contentDescription = "Duplicate variant",
                tint = palette.primary,
                onClick = onDuplicate,
                testTag = "variant_duplicate_button",
            )
            NeumorphicIconButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete variant",
                tint = palette.error,
                onClick = { showDeleteConfirm = true },
                testTag = "variant_delete_button",
            )
        }

        // Scrollable Body
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ATS Match Summary Card
            item {
                NeumorphicCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Analytics,
                                    contentDescription = null,
                                    tint = scoreColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "ATS Keyword Alignment",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textSecondary,
                                )
                            }
                            Text(
                                text = "${variant.matchedKeywords.size} matched • ${variant.missingKeywords.size} gaps",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textTertiary,
                            )
                        }
                        Text(
                            text = "$score%",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = scoreColor,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    NeumorphicProgressIndicator(progress = score / 100f, color = scoreColor)

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VariantStatus.entries.forEach { st ->
                            val isSelected = st.name == variant.status
                            val stIcon = when (st) {
                                VariantStatus.APPLIED -> Icons.Rounded.CheckCircle
                                VariantStatus.READY -> Icons.Rounded.TaskAlt
                                VariantStatus.DRAFT -> Icons.Rounded.EditNote
                            }
                            NeumorphicChip(
                                text = st.label,
                                selected = isSelected,
                                tint = if (isSelected) palette.primary else palette.textSecondary,
                                leadingIcon = stIcon,
                                onClick = { onStatusChange(st) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NeumorphicChip(
                            text = "Apply via Gmail",
                            selected = true,
                            tint = palette.primary,
                            containerColor = palette.primaryContainer,
                            leadingIcon = Icons.Rounded.Mail,
                            onClick = { showGmailSheet = true },
                        )
                        NeumorphicChip(
                            text = "Send on WhatsApp",
                            selected = true,
                            tint = palette.success,
                            containerColor = palette.successContainer,
                            leadingIcon = Icons.Rounded.Forum,
                            onClick = {
                                exportError = null
                                exportMessage = null
                                isExporting = true
                                scope.launch {
                                    val result = pdfManager.exportVariantToPdf(
                                        variant = variant,
                                        sourcePdfPath = sourcePdfPath,
                                        attachedPageIndices = attachedPageIndices,
                                        extraCertFiles = extraFileList,
                                    )
                                    isExporting = false
                                    result.onSuccess { file ->
                                        WhatsAppChannelHelper.sharePdfViaWhatsApp(
                                            context = context,
                                            file = file,
                                            jobTitle = variant.jobTitle,
                                            companyName = variant.companyName,
                                        ).onSuccess { direct ->
                                            if (linkedApplication == null) {
                                                val msg = WhatsAppChannelHelper.buildApplicationMessage(
                                                    variant.jobTitle,
                                                    variant.companyName,
                                                )
                                                onLogApplication("", "", msg, 5, ApplicationChannel.WHATSAPP)
                                            }
                                            exportMessage = if (direct) "Opened in WhatsApp & tracked" else "Opened share sheet & tracked"
                                        }.onFailure { err ->
                                            exportError = err.localizedMessage ?: "Failed to share on WhatsApp."
                                        }
                                    }.onFailure { err ->
                                        exportError = err.localizedMessage ?: "Failed to export PDF."
                                    }
                                }
                            },
                        )
                        NeumorphicChip(
                            text = "Copy Message",
                            selected = false,
                            leadingIcon = Icons.Rounded.ContentCopy,
                            onClick = {
                                val msg = WhatsAppChannelHelper.buildApplicationMessage(variant.jobTitle, variant.companyName)
                                clipboard.setText(AnnotatedString(msg))
                                exportMessage = "Copied WhatsApp application message"
                            },
                        )
                    }
                    if (linkedApplication != null) {
                        Spacer(Modifier.height(10.dp))
                        val appStage = ApplicationStage.safeFrom(linkedApplication.stage)
                        val appChannel = ApplicationChannel.safeFrom(linkedApplication.channel)
                        val relDate = GmailHelper.formatRelativeDate(linkedApplication.appliedAtMs)
                        NeumorphicChip(
                            text = "Tracked: ${appChannel.label} • ${appStage.label} • $relDate",
                            selected = true,
                            tint = palette.accent,
                            containerColor = palette.accentContainer,
                            leadingIcon = Icons.Rounded.TrackChanges,
                            onClick = onOpenTracker,
                        )
                    }
                }
            }

            // Tab Switcher
            item {
                NeumorphicSegmentedControl(
                    options = VariantDetailTab.entries,
                    selectedOption = activeTab,
                    onOptionSelected = { activeTab = it },
                    labelForOption = { it.label },
                )
            }

            if (exportError != null) {
                item {
                    AtelierErrorCard(
                        title = "Export issue",
                        message = exportError.orEmpty(),
                    )
                }
            }
            if (exportMessage != null) {
                item {
                    NeumorphicSurface(
                        recessed = true,
                        cornerRadius = 14.dp,
                        surfaceColor = palette.successContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = exportMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.success,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            when (activeTab) {
                VariantDetailTab.PREVIEW -> {
                    item {
                        EditorialCvPreviewSheet(variant = variant)
                    }
                    item {
                        CertificatesSectionCard(
                            sourcePdfPath = sourcePdfPath,
                            sourcePageCount = sourcePageCount,
                            attachedPageIndices = attachedPageIndices,
                            extraCertFiles = extraCertFiles,
                            pdfManager = pdfManager,
                            onToggleSourcePage = { pageIdx ->
                                val next = if (pageIdx in attachedPageIndices) {
                                    attachedPageIndices.filterNot { it == pageIdx }
                                } else {
                                    (attachedPageIndices + pageIdx).sorted()
                                }
                                onUpdateAttachedPages(next)
                            },
                            onSelectAllAfterPage1 = {
                                if (sourcePageCount > 1) {
                                    onUpdateAttachedPages((1 until sourcePageCount).toList())
                                }
                            },
                            onClearSourcePages = {
                                onUpdateAttachedPages(emptyList())
                            },
                            onAttachExtraClick = {
                                extraCertPicker.launch(arrayOf("application/pdf", "image/*"))
                            },
                            onDeleteExtraFile = { item ->
                                certStore?.deleteAttachment(item.file)
                                extraCertFiles = certStore?.listAttachments(variant.id).orEmpty()
                                exportMessage = "Removed \"${item.displayName}\""
                            },
                        )
                    }
                    if (variant.tailorNotes.isNotBlank()) {
                        item {
                            NeumorphicCard(cornerRadius = 20.dp, contentPadding = PaddingValues(18.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "AI Strategy Notes",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primary,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = variant.tailorNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }

                VariantDetailTab.EDIT -> {
                    item {
                        NeumorphicCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                NeumorphicTextField(
                                    value = editJobTitle,
                                    onValueChange = { editJobTitle = it },
                                    label = "Target Job Title",
                                )
                                NeumorphicTextField(
                                    value = editCompany,
                                    onValueChange = { editCompany = it },
                                    label = "Company",
                                )
                                NeumorphicTextField(
                                    value = editContact,
                                    onValueChange = { editContact = it },
                                    label = "Header / Contact Lines",
                                    singleLine = false,
                                    minLines = 2,
                                    maxLines = 4,
                                )
                                NeumorphicTextField(
                                    value = editHeadline,
                                    onValueChange = { editHeadline = it },
                                    label = "Tailored Headline",
                                )
                                NeumorphicTextField(
                                    value = editSummary,
                                    onValueChange = { editSummary = it },
                                    label = "Professional Summary",
                                    singleLine = false,
                                    minLines = 4,
                                    maxLines = 8,
                                )
                                NeumorphicTextField(
                                    value = editSkillsText,
                                    onValueChange = { editSkillsText = it },
                                    label = "Skills (comma-separated)",
                                    singleLine = false,
                                    minLines = 2,
                                    maxLines = 4,
                                )
                                NeumorphicTextField(
                                    value = editProjects,
                                    onValueChange = { editProjects = it },
                                    label = "Projects & Highlights",
                                    singleLine = false,
                                    minLines = 2,
                                    maxLines = 6,
                                )
                                NeumorphicTextField(
                                    value = editEducation,
                                    onValueChange = { editEducation = it },
                                    label = "Education",
                                    singleLine = false,
                                    minLines = 2,
                                    maxLines = 5,
                                )
                                NeumorphicTextField(
                                    value = editCertifications,
                                    onValueChange = { editCertifications = it },
                                    label = "Certifications & Licenses (never removed)",
                                    singleLine = false,
                                    minLines = 2,
                                    maxLines = 6,
                                )
                                NeumorphicTextField(
                                    value = editLanguages,
                                    onValueChange = { editLanguages = it },
                                    label = "Languages",
                                    singleLine = false,
                                    minLines = 1,
                                    maxLines = 3,
                                )
                                NeumorphicTextField(
                                    value = editAwards,
                                    onValueChange = { editAwards = it },
                                    label = "Awards & Honors",
                                    singleLine = false,
                                    minLines = 1,
                                    maxLines = 4,
                                )
                                NeumorphicTextField(
                                    value = editReferences,
                                    onValueChange = { editReferences = it },
                                    label = "References / Referees",
                                    singleLine = false,
                                    minLines = 2,
                                    maxLines = 5,
                                )
                                NeumorphicTextField(
                                    value = editNotes,
                                    onValueChange = { editNotes = it },
                                    label = "Notes",
                                    singleLine = false,
                                    minLines = 2,
                                    maxLines = 5,
                                )
                            }
                        }
                    }

                    // Role-by-role bullets editors
                    items(editRoles.size) { index ->
                        val role = editRoles[index]
                        var bulletsJoined by remember(variant.id, index, variant.updatedAt) {
                            mutableStateOf(role.bullets.joinToString("\n"))
                        }
                        NeumorphicCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Experience #${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primary,
                                )
                                NeumorphicTextField(
                                    value = role.role,
                                    onValueChange = { v ->
                                        editRoles = editRoles.toMutableList().also { list ->
                                            list[index] = list[index].copy(role = v)
                                        }
                                    },
                                    label = "Role Title",
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NeumorphicTextField(
                                        value = role.company,
                                        onValueChange = { v ->
                                            editRoles = editRoles.toMutableList().also { list ->
                                                list[index] = list[index].copy(company = v)
                                            }
                                        },
                                        label = "Company",
                                        modifier = Modifier.weight(1f),
                                    )
                                    NeumorphicTextField(
                                        value = role.period,
                                        onValueChange = { v ->
                                            editRoles = editRoles.toMutableList().also { list ->
                                                list[index] = list[index].copy(period = v)
                                            }
                                        },
                                        label = "Period",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                NeumorphicTextField(
                                    value = bulletsJoined,
                                    onValueChange = { v ->
                                        bulletsJoined = v
                                        val parsedBullets = v.lines().map { it.trim() }.filter { it.isNotEmpty() }
                                        editRoles = editRoles.toMutableList().also { list ->
                                            list[index] = list[index].copy(bullets = parsedBullets)
                                        }
                                    },
                                    label = "Bullets (one per line)",
                                    singleLine = false,
                                    minLines = 4,
                                    maxLines = 8,
                                )
                            }
                        }
                    }

                    item {
                        NeumorphicButton(
                            text = "Save Edits to Cloud",
                            leadingIcon = Icons.Rounded.Save,
                            onClick = {
                                val parsedSkills = editSkillsText.split(',')
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                onSaveChanges(
                                    editJobTitle,
                                    editCompany,
                                    editContact,
                                    editHeadline,
                                    editSummary,
                                    parsedSkills,
                                    editRoles,
                                    editEducation,
                                    editProjects,
                                    editCertifications,
                                    editLanguages,
                                    editAwards,
                                    editReferences,
                                    editNotes,
                                    editStatus,
                                )
                                activeTab = VariantDetailTab.PREVIEW
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                VariantDetailTab.JOB_DESC -> {
                    item {
                        NeumorphicCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (variant.matchedKeywords.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.success,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Matched Keywords",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.success,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        variant.matchedKeywords.forEach { kw ->
                                            NeumorphicChip(
                                                text = kw,
                                                selected = true,
                                                tint = palette.success,
                                                containerColor = palette.successContainer,
                                                leadingIcon = Icons.Rounded.Check,
                                            )
                                        }
                                    }
                                }
                                if (variant.missingKeywords.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = palette.warning,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Gaps / Missing Keywords",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.warning,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        variant.missingKeywords.forEach { kw ->
                                            NeumorphicChip(
                                                text = kw,
                                                selected = true,
                                                tint = palette.warning,
                                                containerColor = palette.warningContainer,
                                                leadingIcon = Icons.Rounded.WarningAmber,
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = palette.divider)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Original Job Description",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                    )
                                }
                                Text(
                                    text = variant.jobDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }

        // Animated PDF typesetting strip
        AtelierPdfExportBanner(visible = isExporting)

        // Bottom Export Action Bar
        NeumorphicSurface(
            cornerRadius = 0.dp,
            elevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NeumorphicIconButton(
                    icon = Icons.Rounded.Download,
                    contentDescription = "Save PDF copy to device",
                    tint = palette.primary,
                    enabled = !isExporting,
                    testTag = "variant_save_copy_button",
                    onClick = {
                        exportError = null
                        exportMessage = null
                        isExporting = true
                        scope.launch {
                            val result = pdfManager.exportVariantToPdf(
                                variant = variant,
                                sourcePdfPath = sourcePdfPath,
                                attachedPageIndices = attachedPageIndices,
                                extraCertFiles = extraFileList,
                            )
                            isExporting = false
                            result.onSuccess { file ->
                                pendingSaveFile = file
                                val safeSlug = "${variant.jobTitle}_${variant.companyName}"
                                    .replace(Regex("[^a-zA-Z0-9]+"), "_")
                                    .trim('_')
                                    .take(36)
                                    .ifBlank { "tailored_cv" }
                                saveCopyLauncher.launch("${safeSlug}.pdf")
                            }.onFailure { err ->
                                exportError = err.localizedMessage ?: "Failed to build PDF copy."
                            }
                        }
                    },
                )
                NeumorphicButton(
                    text = "Print",
                    leadingIcon = Icons.Rounded.Print,
                    accentStyle = false,
                    enabled = !isExporting,
                    modifier = Modifier.weight(1f),
                    testTag = "variant_print_button",
                    onClick = {
                        exportError = null
                        exportMessage = null
                        isExporting = true
                        scope.launch {
                            val result = pdfManager.exportVariantToPdf(
                                variant = variant,
                                sourcePdfPath = sourcePdfPath,
                                attachedPageIndices = attachedPageIndices,
                                extraCertFiles = extraFileList,
                            )
                            isExporting = false
                            result.onSuccess { file ->
                                val activity = context.findActivity() ?: context
                                pdfManager.printPdfFile(activity, file, "${variant.jobTitle}_CV")
                            }.onFailure { err ->
                                exportError = err.localizedMessage ?: "Failed to prepare PDF for printing."
                            }
                        }
                    },
                )
                NeumorphicButton(
                    text = if (isExporting) "Building…" else "Export PDF",
                    leadingIcon = Icons.Rounded.Share,
                    loading = isExporting,
                    enabled = !isExporting,
                    modifier = Modifier.weight(1.25f),
                    testTag = "variant_export_pdf_button",
                    onClick = {
                        exportError = null
                        exportMessage = null
                        isExporting = true
                        scope.launch {
                            val result = pdfManager.exportVariantToPdf(
                                variant = variant,
                                sourcePdfPath = sourcePdfPath,
                                attachedPageIndices = attachedPageIndices,
                                extraCertFiles = extraFileList,
                            )
                            isExporting = false
                            result.onSuccess { file ->
                                pdfManager.sharePdfFile(
                                    file = file,
                                    subject = "${variant.jobTitle} CV",
                                )
                            }.onFailure { err ->
                                exportError = err.localizedMessage ?: "Failed to export PDF."
                            }
                        }
                    },
                )
            }
        }
    }

    if (showGmailSheet) {
        GmailApplySheet(
            variant = variant,
            pdfManager = pdfManager,
            coverEmailState = coverEmailState,
            onDraftWithAi = onDraftCoverEmail,
            onResetDraftState = onResetCoverEmail,
            onLogApplication = onLogApplication,
            onDismiss = {
                showGmailSheet = false
                onResetCoverEmail()
            },
            onResultMessage = { msg -> exportMessage = msg },
            sourcePdfPath = sourcePdfPath,
            extraCertFiles = extraFileList,
        )
    }

    if (showDeleteConfirm) {
        NeumorphicDialog(
            title = "Delete Variant?",
            message = "Delete the tailored CV for \"${variant.jobTitle}\"? Your original base PDF will remain safe.",
            confirmText = "Delete",
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialCvPreviewSheet(variant: CvVariant) {
    val paperBg = Color(0xFFFDFEFE)
    val ink = Color(0xFF1A2538)
    val cobalt = Color(0xFF254A85)
    val teal = Color(0xFF0D9488)
    val muted = Color(0xFF56667E)
    val rule = Color(0xFFD6DEEA)

    val contactLines = variant.contactHeader.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val displayName = contactLines.firstOrNull() ?: variant.baseCvTitle.ifBlank { "Tailored Resume" }
    val contactMeta = contactLines.drop(1).joinToString("  •  ")
    val roles = remember(variant.tailoredExperience) {
        variant.tailoredExperience.map { ExperienceRole.decode(it) }
    }

    NeumorphicSurface(
        cornerRadius = 18.dp,
        elevation = 8.dp,
        surfaceColor = paperBg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Cobalt Accent Bar mirroring exported PDF
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(cobalt),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = displayName,
                        fontFamily = LoraSerifFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        color = ink,
                    )
                    if (variant.tailoredHeadline.isNotBlank()) {
                        Text(
                            text = variant.tailoredHeadline,
                            style = MaterialTheme.typography.titleSmall,
                            color = cobalt,
                        )
                    }
                    if (contactMeta.isNotBlank()) {
                        Text(
                            text = contactMeta,
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                        )
                    }
                }

                HorizontalDivider(color = rule)

                if (variant.tailoredSummary.isNotBlank()) {
                    CvSectionHeading("Professional Summary", cobalt, rule)
                    Text(
                        text = variant.tailoredSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ink,
                    )
                }

                if (variant.tailoredSkills.isNotEmpty()) {
                    CvSectionHeading("Core Skills", cobalt, rule)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        variant.tailoredSkills.forEach { skill ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50.dp))
                                    .background(Color(0xFFEBF1FA))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = skill,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cobalt,
                                )
                            }
                        }
                    }
                }

                if (roles.isNotEmpty()) {
                    CvSectionHeading("Relevant Experience", cobalt, rule)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        roles.forEach { role ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = buildString {
                                        append(role.role)
                                        if (role.company.isNotBlank()) append(" — ${role.company}")
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ink,
                                )
                                if (role.period.isNotBlank()) {
                                    Text(
                                        text = role.period,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = teal,
                                    )
                                }
                                role.bullets.forEach { bullet ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("•", color = cobalt, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ink,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (variant.tailoredProjects.isNotBlank()) {
                    CvSectionHeading("Projects & Highlights", cobalt, rule)
                    Text(
                        text = variant.tailoredProjects,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink,
                    )
                }

                if (variant.tailoredEducation.isNotBlank()) {
                    CvSectionHeading("Education", cobalt, rule)
                    Text(
                        text = variant.tailoredEducation,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink,
                    )
                }

                if (variant.tailoredCertifications.isNotBlank()) {
                    CvSectionHeading("Certifications & Licenses", cobalt, rule)
                    Text(
                        text = variant.tailoredCertifications,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink,
                    )
                }

                if (variant.tailoredLanguages.isNotBlank()) {
                    CvSectionHeading("Languages", cobalt, rule)
                    Text(
                        text = variant.tailoredLanguages,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink,
                    )
                }

                if (variant.tailoredAwards.isNotBlank()) {
                    CvSectionHeading("Awards & Honors", cobalt, rule)
                    Text(
                        text = variant.tailoredAwards,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink,
                    )
                }

                if (variant.tailoredReferences.isNotBlank()) {
                    CvSectionHeading("References", cobalt, rule)
                    Text(
                        text = variant.tailoredReferences,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun CvSectionHeading(title: String, cobalt: Color, rule: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            ),
            color = cobalt,
        )
        HorizontalDivider(color = rule)
    }
}
