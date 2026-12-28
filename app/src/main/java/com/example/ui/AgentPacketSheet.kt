package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgentApplicationPacket
import com.example.data.ApplicationChannel
import com.example.data.GmailHelper
import com.example.data.PdfStorageManager
import com.example.data.WhatsAppChannelHelper
import com.example.ui.theme.AtelierErrorCard
import com.example.ui.theme.AtelierFloatingSticker
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgentPacketSheet(
    packet: AgentApplicationPacket,
    sourcePdfPath: String,
    extraCertFiles: List<File>,
    pdfManager: PdfStorageManager,
    onApproveSendGmail: (
        recipientEmail: String,
        subject: String,
        body: String,
        channel: ApplicationChannel,
    ) -> Unit,
    onApproveSendWhatsApp: (message: String) -> Unit,
    onInspectVariant: (String) -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val palette = NeumorphicTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var toEmail by remember(packet.variant.id) { mutableStateOf(packet.suggestedRecipientEmail) }
    var subject by remember(packet.variant.id) { mutableStateOf(packet.emailSubject) }
    var body by remember(packet.variant.id) { mutableStateOf(packet.emailBody) }
    var isLaunching by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val variant = packet.variant
    val certPageCount = variant.attachedPageIndices.size
    val score = variant.atsMatchScore.toInt().coerceIn(0, 100)
    val scoreColor = when {
        score >= 80 -> palette.success
        score >= 60 -> palette.accent
        else -> palette.warning
    }
    val emailError = toEmail.isNotBlank() && !GmailHelper.isValidEmail(toEmail)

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AtelierFloatingSticker(
                    stickerRes = R.drawable.img_agent_sticker_1798360966659,
                    contentDescription = "AI Application Agent sticker",
                    size = 54.dp,
                    cornerRadius = 16.dp,
                    accentColor = palette.primary,
                    amplitudeDp = 2.5f,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Agent Packet Ready",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${variant.jobTitle}${if (variant.companyName.isNotBlank()) " • ${variant.companyName}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primary,
                    )
                }
                Text(
                    text = "$score%",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = scoreColor,
                )
            }

            // Packet Summary Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NeumorphicChip(
                    text = "$certPageCount cert page(s) attached",
                    selected = certPageCount > 0,
                    tint = if (certPageCount > 0) palette.success else palette.warning,
                    containerColor = if (certPageCount > 0) palette.successContainer else palette.warningContainer,
                    leadingIcon = Icons.Rounded.Verified,
                )
                if (variant.tailoredCertifications.isNotBlank()) {
                    NeumorphicChip(
                        text = "Certs kept",
                        selected = true,
                        tint = palette.success,
                        containerColor = palette.successContainer,
                        leadingIcon = Icons.Rounded.CheckCircle,
                    )
                }
                if (variant.tailoredLanguages.isNotBlank()) {
                    NeumorphicChip(text = "Languages kept", selected = true, tint = palette.primary)
                }
                if (variant.tailoredReferences.isNotBlank()) {
                    NeumorphicChip(text = "Referees kept", selected = true, tint = palette.primary)
                }
                NeumorphicChip(
                    text = "Inspect Full CV",
                    selected = false,
                    leadingIcon = Icons.Rounded.Visibility,
                    onClick = {
                        onInspectVariant(variant.id)
                    },
                )
            }

            // Drafted Gmail Section
            NeumorphicCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mail,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Review before sending (Human Approval)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                        )
                    }
                    NeumorphicTextField(
                        value = toEmail,
                        onValueChange = { toEmail = it },
                        label = "Recruiter Email",
                        placeholder = "careers@company.com",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        testTag = "agent_to_input",
                    )
                    if (emailError) {
                        Text(
                            text = "Enter a valid email address or clear to pick inside Gmail.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.error,
                        )
                    }
                    NeumorphicTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = "Email Subject",
                        testTag = "agent_subject_input",
                    )
                    NeumorphicTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = "Cover Email Draft",
                        singleLine = false,
                        minLines = 5,
                        maxLines = 10,
                        testTag = "agent_body_input",
                    )
                }
            }

            // Pre-Apply Checklist
            if (packet.actionChecklist.isNotEmpty()) {
                NeumorphicCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = null,
                                tint = palette.success,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Agent Pre-Apply Checklist",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                        }
                        packet.actionChecklist.forEach { item ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text("•", color = palette.success, fontWeight = FontWeight.Bold)
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Interview Prep Questions
            if (packet.interviewQuestions.isNotEmpty()) {
                NeumorphicCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Quiz,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Likely Interview Questions",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                        }
                        packet.interviewQuestions.forEachIndexed { idx, q ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accent,
                                )
                                Text(
                                    text = q,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            if (localError != null) {
                AtelierErrorCard(
                    title = "Couldn't launch app",
                    message = localError.orEmpty(),
                )
            }

            HorizontalDivider(color = palette.divider)

            // Primary Approve & Send Gmail
            NeumorphicButton(
                text = if (isLaunching) "Building Full PDF…" else "Approve & Open Gmail",
                leadingIcon = Icons.AutoMirrored.Rounded.Send,
                loading = isLaunching,
                enabled = !isLaunching && !emailError,
                testTag = "agent_approve_gmail_button",
                onClick = {
                    localError = null
                    isLaunching = true
                    scope.launch {
                        val exportRes = pdfManager.exportVariantToPdf(
                            variant = variant,
                            sourcePdfPath = sourcePdfPath,
                            attachedPageIndices = variant.attachedPageIndices.map { it.toInt() },
                            extraCertFiles = extraCertFiles,
                        )
                        val pdfFile = exportRes.getOrNull()
                        if (pdfFile == null) {
                            isLaunching = false
                            localError = exportRes.exceptionOrNull()?.localizedMessage
                                ?: "Failed to build PDF packet with certificates."
                            return@launch
                        }
                        val sendRes = GmailHelper.sendApplicationViaGmail(
                            context = context,
                            pdfFile = pdfFile,
                            recipientEmail = toEmail.trim(),
                            subject = subject.trim(),
                            body = body.trim(),
                        )
                        isLaunching = false
                        sendRes.onSuccess { directGmail ->
                            val channel = if (directGmail) ApplicationChannel.GMAIL else ApplicationChannel.EMAIL
                            onApproveSendGmail(toEmail.trim(), subject.trim(), body.trim(), channel)
                            onNotify(
                                if (directGmail) "Opened Gmail with full CV & certificates" else "Opened email app with full CV packet",
                            )
                            onDismiss()
                        }.onFailure { err ->
                            localError = err.localizedMessage ?: "Failed to launch email client."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeumorphicButton(
                    text = "Send on WhatsApp",
                    leadingIcon = Icons.Rounded.Forum,
                    accentStyle = false,
                    enabled = !isLaunching,
                    modifier = Modifier.weight(1f),
                    testTag = "agent_approve_whatsapp_button",
                    onClick = {
                        localError = null
                        isLaunching = true
                        scope.launch {
                            val exportRes = pdfManager.exportVariantToPdf(
                                variant = variant,
                                sourcePdfPath = sourcePdfPath,
                                attachedPageIndices = variant.attachedPageIndices.map { it.toInt() },
                                extraCertFiles = extraCertFiles,
                            )
                            isLaunching = false
                            exportRes.onSuccess { file ->
                                WhatsAppChannelHelper.sharePdfViaWhatsApp(
                                    context = context,
                                    file = file,
                                    jobTitle = variant.jobTitle,
                                    companyName = variant.companyName,
                                ).onSuccess {
                                    onApproveSendWhatsApp(packet.whatsappMessage)
                                    onNotify("Opened WhatsApp with full CV & certificates")
                                    onDismiss()
                                }.onFailure { err ->
                                    localError = err.localizedMessage ?: "Failed to launch WhatsApp."
                                }
                            }.onFailure { err ->
                                localError = err.localizedMessage ?: "Failed to build PDF packet."
                            }
                        }
                    },
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}
