package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ApplicationChannel
import com.example.data.ApplicationStage
import com.example.data.CvVariant
import com.example.data.GmailHelper
import com.example.data.PdfStorageManager
import com.example.ui.theme.AtelierErrorCard
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicSwitch
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GmailApplySheet(
    variant: CvVariant,
    pdfManager: PdfStorageManager,
    coverEmailState: CoverEmailState,
    onDraftWithAi: (recipientEmail: String) -> Unit,
    onResetDraftState: () -> Unit,
    onLogApplication: (
        recipientEmail: String,
        subject: String,
        coverMessage: String,
        followUpDays: Int,
        channel: ApplicationChannel,
    ) -> Unit,
    onDismiss: () -> Unit,
    onResultMessage: (String) -> Unit,
    sourcePdfPath: String = "",
    extraCertFiles: List<File> = emptyList(),
) {
    val palette = NeumorphicTheme.palette
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val gmailInstalled = remember(context) { GmailHelper.installedGmailPackage(context) != null }
    val detectedEmails = remember(variant.jobDescription) {
        GmailHelper.extractEmails(variant.jobDescription)
    }
    val candidateName = remember(variant.contactHeader) {
        GmailHelper.extractCandidateName(variant.contactHeader)
    }

    var toEmail by remember(variant.id) {
        mutableStateOf(detectedEmails.firstOrNull().orEmpty())
    }
    var ccEmail by remember(variant.id) { mutableStateOf("") }
    var subject by remember(variant.id) {
        mutableStateOf(GmailHelper.buildSubject(variant.jobTitle, variant.companyName, candidateName))
    }
    var body by remember(variant.id) {
        mutableStateOf(GmailHelper.buildCoverEmail(variant))
    }
    var attachPdf by remember { mutableStateOf(true) }
    var trackApplication by remember { mutableStateOf(true) }
    var followUpDays by remember { mutableIntStateOf(5) }
    var isLaunching by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(coverEmailState) {
        if (coverEmailState is CoverEmailState.Ready) {
            subject = coverEmailState.draft.subject
            body = coverEmailState.draft.body
            onResetDraftState()
        }
    }

    val isDrafting = coverEmailState is CoverEmailState.Generating
    val emailError = toEmail.isNotBlank() && !GmailHelper.isValidEmail(toEmail)
    val ccError = ccEmail.isNotBlank() && !GmailHelper.isValidEmail(ccEmail)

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    NeumorphicSurface(
                        cornerRadius = 14.dp,
                        elevation = 4.dp,
                        surfaceColor = if (gmailInstalled) palette.primaryContainer else palette.accentContainer,
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mail,
                            contentDescription = null,
                            tint = if (gmailInstalled) palette.primary else palette.accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = if (gmailInstalled) "Apply via Gmail" else "Apply via Email",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = if (gmailInstalled) {
                                "Gmail ready • Attaches PDF & logs tracker"
                            } else {
                                "Opens your default email app with PDF"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (gmailInstalled) palette.success else palette.textSecondary,
                        )
                    }
                }
                NeumorphicIconButton(
                    icon = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy email message",
                    onClick = {
                        val copyText = "Subject: $subject\n\n$body"
                        clipboard.setText(AnnotatedString(copyText))
                        onResultMessage("Copied subject & cover email")
                    },
                    testTag = "gmail_copy_email_button",
                )
            }

            // Detected recruiter email quick chips
            if (detectedEmails.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AlternateEmail,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Found in job description",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        detectedEmails.take(4).forEach { email ->
                            NeumorphicChip(
                                text = email,
                                selected = toEmail.equals(email, ignoreCase = true),
                                tint = palette.primary,
                                leadingIcon = Icons.Rounded.CheckCircle,
                                onClick = { toEmail = email },
                            )
                        }
                    }
                }
            }

            // Recipient To & optional CC
            NeumorphicTextField(
                value = toEmail,
                onValueChange = {
                    toEmail = it
                    localError = null
                },
                label = "To (Recruiter / HR Email)",
                placeholder = "careers@company.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                testTag = "gmail_to_input",
            )
            if (emailError) {
                Text(
                    text = "Enter a valid email address or leave blank to choose in Gmail.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.error,
                )
            }

            NeumorphicTextField(
                value = ccEmail,
                onValueChange = {
                    ccEmail = it
                    localError = null
                },
                label = "CC (Optional)",
                placeholder = "referral@company.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                testTag = "gmail_cc_input",
            )
            if (ccError) {
                Text(
                    text = "Enter a valid CC email address.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.error,
                )
            }

            NeumorphicTextField(
                value = subject,
                onValueChange = { subject = it },
                label = "Subject",
                placeholder = "Application: ${variant.jobTitle}",
                testTag = "gmail_subject_input",
            )

            // Body + AI Draft shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Cover Email",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary,
                )
                NeumorphicChip(
                    text = if (isDrafting) "Drafting…" else "AI Rewrite",
                    selected = true,
                    tint = palette.accent,
                    containerColor = palette.accentContainer,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        if (!isDrafting) {
                            localError = null
                            onDraftWithAi(toEmail.trim())
                        }
                    },
                )
            }

            if (coverEmailState is CoverEmailState.Error) {
                Text(
                    text = coverEmailState.message,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.error,
                )
            }

            NeumorphicTextField(
                value = body,
                onValueChange = { body = it },
                label = "",
                placeholder = "Write your application message…",
                singleLine = false,
                minLines = 6,
                maxLines = 12,
                testTag = "gmail_body_input",
            )

            HorizontalDivider(color = palette.divider)

            // Attach PDF + Tracker toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Attach tailored CV PDF",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                        )
                        val certPagesCount = variant.attachedPageIndices.size
                        val extraFilesCount = extraCertFiles.size
                        Text(
                            text = buildString {
                                append("Generated offline from your latest edits")
                                if (certPagesCount > 0 || extraFilesCount > 0) {
                                    append(" • Includes ")
                                    val parts = mutableListOf<String>()
                                    if (certPagesCount > 0) parts.add("$certPagesCount cert page(s)")
                                    if (extraFilesCount > 0) parts.add("$extraFilesCount extra file(s)")
                                    append(parts.joinToString(" & "))
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (certPagesCount > 0 || extraFilesCount > 0) palette.success else palette.textTertiary,
                        )
                    }
                }
                NeumorphicSwitch(
                    checked = attachPdf,
                    onCheckedChange = { attachPdf = it },
                    contentDescription = "Attach tailored CV PDF",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrackChanges,
                        contentDescription = null,
                        tint = palette.success,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Log in Application Tracker",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary,
                        )
                        Text(
                            text = "Marks variant Applied & sets follow-up reminder",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary,
                        )
                    }
                }
                NeumorphicSwitch(
                    checked = trackApplication,
                    onCheckedChange = { trackApplication = it },
                    contentDescription = "Log in Application Tracker",
                )
            }

            if (trackApplication) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = palette.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Follow-up reminder",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3 to "3 days", 5 to "5 days", 7 to "7 days", 0 to "None").forEach { (days, label) ->
                            NeumorphicChip(
                                text = label,
                                selected = followUpDays == days,
                                tint = palette.primary,
                                onClick = { followUpDays = days },
                            )
                        }
                    }
                }
            }

            if (localError != null) {
                AtelierErrorCard(
                    title = "Couldn't open email",
                    message = localError.orEmpty(),
                )
            }

            Spacer(Modifier.height(4.dp))

            NeumorphicButton(
                text = when {
                    isLaunching -> "Preparing Gmail…"
                    gmailInstalled && trackApplication -> "Open Gmail & Track"
                    gmailInstalled -> "Open in Gmail"
                    trackApplication -> "Send Email & Track"
                    else -> "Open Email App"
                },
                leadingIcon = Icons.AutoMirrored.Rounded.Send,
                loading = isLaunching,
                enabled = !isLaunching && !emailError && !ccError,
                testTag = "gmail_send_submit_button",
                onClick = {
                    localError = null
                    isLaunching = true
                    scope.launch {
                        val pdfFile = if (attachPdf) {
                            val exportResult = pdfManager.exportVariantToPdf(
                                variant = variant,
                                sourcePdfPath = sourcePdfPath,
                                attachedPageIndices = variant.attachedPageIndices.map { it.toInt() },
                                extraCertFiles = extraCertFiles,
                            )
                            val file = exportResult.getOrNull()
                            if (file == null) {
                                isLaunching = false
                                localError = exportResult.exceptionOrNull()?.localizedMessage
                                    ?: "Could not prepare PDF attachment."
                                return@launch
                            }
                            file
                        } else null

                        val sendResult = GmailHelper.sendApplicationViaGmail(
                            context = context,
                            pdfFile = pdfFile,
                            recipientEmail = toEmail.trim(),
                            subject = subject.trim(),
                            body = body.trim(),
                            ccEmail = ccEmail.trim(),
                        )
                        isLaunching = false
                        sendResult.onSuccess { directGmail ->
                            val usedChannel = if (directGmail) ApplicationChannel.GMAIL else ApplicationChannel.EMAIL
                            if (trackApplication) {
                                onLogApplication(
                                    toEmail.trim(),
                                    subject.trim(),
                                    body.trim(),
                                    followUpDays,
                                    usedChannel,
                                )
                            }
                            onResultMessage(
                                if (directGmail) {
                                    "Opened in Gmail${if (attachPdf) " with PDF attached" else ""}"
                                } else {
                                    "Opened email app${if (attachPdf) " with PDF attached" else ""}"
                                },
                            )
                            onDismiss()
                        }.onFailure { err ->
                            localError = err.localizedMessage ?: "Failed to open email client."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
