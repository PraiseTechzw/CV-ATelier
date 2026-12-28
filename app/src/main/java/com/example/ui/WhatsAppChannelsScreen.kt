package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.SavedWhatsAppChannel
import com.example.data.WhatsAppChannelHelper
import com.example.data.WhatsAppChannelsStore
import com.example.ui.theme.AtelierAnimatedHeader
import com.example.ui.theme.AtelierEmptyStateCard
import com.example.ui.theme.AtelierFloatingSticker
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicCard
import com.example.ui.theme.NeumorphicChip
import com.example.ui.theme.NeumorphicIconButton
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTextField
import com.example.ui.theme.NeumorphicTheme
import kotlinx.coroutines.launch

private val ChannelCategories = listOf("Jobs", "Tech", "Remote", "Graduates", "Alerts")

@Composable
fun WhatsAppChannelsScreen(
    prefillChannelUrl: String? = null,
    onConsumePrefillUrl: () -> Unit = {},
    onBack: () -> Unit,
    onImportJobPostToTailor: (rawJobPost: String) -> Unit,
) {
    BackHandler { onBack() }

    val palette = NeumorphicTheme.palette
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val store = remember(context) { WhatsAppChannelsStore(context.applicationContext) }
    val channels by store.channelsFlow.collectAsState(initial = emptyList())

    val installedPkg = remember(context) { WhatsAppChannelHelper.installedWhatsAppPackage(context) }
    val isWhatsAppInstalled = installedPkg != null
    val waLabel = when (installedPkg) {
        "com.whatsapp.w4b" -> "WhatsApp Business connected"
        "com.whatsapp" -> "WhatsApp connected"
        else -> "Web & Share fallback ready"
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var draftChannelName by remember { mutableStateOf("") }
    var draftChannelUrl by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf(ChannelCategories.first()) }
    var draftNotes by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(prefillChannelUrl) {
        if (!prefillChannelUrl.isNullOrBlank()) {
            draftChannelUrl = prefillChannelUrl
            draftChannelName = ""
            draftNotes = ""
            addError = null
            showAddDialog = true
            onConsumePrefillUrl()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Animated Header
            item {
                AtelierAnimatedHeader(
                    eyebrow = "Job Channels Hub",
                    title = "WhatsApp Channels",
                    accentColor = palette.success,
                    containerTint = palette.successContainer,
                    leading = {
                        NeumorphicIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            testTag = "wa_channels_back_button",
                        )
                    },
                    actions = {
                        NeumorphicIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Add WhatsApp channel",
                            tint = palette.success,
                            onClick = {
                                draftChannelName = ""
                                draftChannelUrl = ""
                                draftNotes = ""
                                addError = null
                                showAddDialog = true
                            },
                            testTag = "wa_add_channel_button",
                        )
                    },
                )
            }

            // Connection Status + Quick Actions
            item {
                NeumorphicCard(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AtelierFloatingSticker(
                            stickerRes = R.drawable.img_whatsapp_channels_sticker_1798360965949,
                            contentDescription = "WhatsApp Channels illustration",
                            size = 56.dp,
                            cornerRadius = 16.dp,
                            accentColor = palette.success,
                            amplitudeDp = 2.5f,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = waLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                            Text(
                                text = "Share or paste any channel job post directly into Tailor Studio.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NeumorphicButton(
                            text = "Paste Job Post",
                            leadingIcon = Icons.Rounded.ContentPaste,
                            accentStyle = true,
                            modifier = Modifier.weight(1.15f),
                            testTag = "wa_paste_job_button",
                            onClick = {
                                val text = clipboard.getText()?.text?.trim().orEmpty()
                                if (text.isBlank()) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Copy a job post from WhatsApp first")
                                    }
                                } else {
                                    val parsed = WhatsAppChannelHelper.parseWhatsAppJobPost(text)
                                    if (parsed.isPureChannelLink && parsed.detectedChannelUrl != null) {
                                        draftChannelUrl = parsed.detectedChannelUrl
                                        draftChannelName = ""
                                        addError = null
                                        showAddDialog = true
                                    } else {
                                        onImportJobPostToTailor(text)
                                    }
                                }
                            },
                        )
                        NeumorphicButton(
                            text = if (isWhatsAppInstalled) "Open App" else "Add Link",
                            leadingIcon = if (isWhatsAppInstalled) Icons.AutoMirrored.Rounded.OpenInNew else Icons.Rounded.Add,
                            accentStyle = false,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (isWhatsAppInstalled) {
                                    val opened = WhatsAppChannelHelper.openWhatsAppApp(context)
                                    if (!opened) {
                                        scope.launch { snackbarHostState.showSnackbar("Could not open WhatsApp") }
                                    }
                                } else {
                                    draftChannelName = ""
                                    draftChannelUrl = ""
                                    draftNotes = ""
                                    addError = null
                                    showAddDialog = true
                                }
                            },
                        )
                    }
                }
            }

            // Honest & Official 2-Tap Workflow Guide
            item {
                NeumorphicSurface(
                    recessed = true,
                    cornerRadius = 20.dp,
                    surfaceColor = palette.surfaceRecessed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "How WhatsApp Channels connect",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.primary,
                            )
                        }
                        WorkflowStepRow(
                            icon = Icons.Rounded.Campaign,
                            text = "1. Save your favorite WhatsApp job channel links below for one-tap access.",
                        )
                        WorkflowStepRow(
                            icon = Icons.Rounded.Share,
                            text = "2. Inside WhatsApp, long-press any job post -> Share -> CV Atelier (or Copy & tap Paste Job Post).",
                        )
                        WorkflowStepRow(
                            icon = Icons.Rounded.AutoAwesome,
                            text = "3. CV Atelier auto-extracts the Role & Company, cleans emojis/formatting, and tailors your PDF.",
                        )
                        WorkflowStepRow(
                            icon = Icons.Rounded.CheckCircle,
                            text = "4. Send the tailored PDF + cover message straight back via WhatsApp. (WhatsApp restricts automatic background channel scraping for privacy.)",
                        )
                    }
                }
            }

            // Saved Channels Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Saved Job Channels (${channels.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textSecondary,
                    )
                    NeumorphicChip(
                        text = "Add Channel",
                        selected = true,
                        leadingIcon = Icons.Rounded.Add,
                        onClick = {
                            draftChannelName = ""
                            draftChannelUrl = ""
                            draftNotes = ""
                            addError = null
                            showAddDialog = true
                        },
                    )
                }
            }

            if (channels.isEmpty()) {
                item {
                    AtelierEmptyStateCard(
                        title = "No saved channels yet",
                        subtitle = "Copy a channel invite link (https://whatsapp.com/channel/…) or share it to CV Atelier to keep all your job feeds organized here.",
                        illustrationRes = R.drawable.img_whatsapp_channels_sticker_1798360965949,
                        accentColor = palette.success,
                        ctaText = "Add Channel Link",
                        ctaIcon = Icons.Rounded.Link,
                        onCtaClick = {
                            draftChannelName = ""
                            draftChannelUrl = ""
                            draftNotes = ""
                            addError = null
                            showAddDialog = true
                        },
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            } else {
                items(channels, key = { it.id }) { channel ->
                    SavedChannelCard(
                        channel = channel,
                        onOpen = {
                            WhatsAppChannelHelper.openWhatsAppChannel(context, channel.inviteUrl)
                                .onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Unable to open link")
                                    }
                                }
                        },
                        onCopyLink = {
                            clipboard.setText(AnnotatedString(channel.inviteUrl))
                            scope.launch { snackbarHostState.showSnackbar("Channel link copied") }
                        },
                        onDelete = {
                            scope.launch {
                                store.removeChannel(channel.id)
                                snackbarHostState.showSnackbar("Removed \"${channel.name}\"")
                            }
                        },
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        )
    }

    if (showAddDialog) {
        Dialog(
            onDismissRequest = { showAddDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            NeumorphicCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                cornerRadius = 26.dp,
                elevation = 12.dp,
                contentPadding = PaddingValues(20.dp),
            ) {
                Text(
                    text = "Save WhatsApp Channel",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Stored offline on this device for instant access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeumorphicTextField(
                        value = draftChannelName,
                        onValueChange = { draftChannelName = it },
                        label = "Channel Name",
                        placeholder = "e.g. Tech Jobs Daily",
                        testTag = "wa_channel_name_input",
                    )
                    NeumorphicTextField(
                        value = draftChannelUrl,
                        onValueChange = {
                            draftChannelUrl = it
                            addError = null
                        },
                        label = "WhatsApp Channel Link *",
                        placeholder = "https://whatsapp.com/channel/...",
                        leadingIcon = Icons.Rounded.Link,
                        testTag = "wa_channel_url_input",
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ChannelCategories.forEach { cat ->
                            NeumorphicChip(
                                text = cat,
                                selected = draftCategory == cat,
                                onClick = { draftCategory = cat },
                            )
                        }
                    }
                    NeumorphicTextField(
                        value = draftNotes,
                        onValueChange = { draftNotes = it },
                        label = "Notes (optional)",
                        placeholder = "e.g. Remote Android & Kotlin roles",
                    )
                    if (addError != null) {
                        Text(
                            text = addError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.error,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NeumorphicButton(
                        text = "Cancel",
                        accentStyle = false,
                        onClick = { showAddDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    NeumorphicButton(
                        text = "Save Channel",
                        leadingIcon = Icons.Rounded.Add,
                        modifier = Modifier.weight(1.2f),
                        testTag = "wa_channel_save_button",
                        onClick = {
                            scope.launch {
                                store.addChannel(
                                    name = draftChannelName,
                                    rawUrl = draftChannelUrl,
                                    category = draftCategory,
                                    notes = draftNotes,
                                ).onSuccess {
                                    showAddDialog = false
                                    snackbarHostState.showSnackbar("Saved \"${it.name}\"")
                                }.onFailure { err ->
                                    addError = err.localizedMessage ?: "Invalid channel link"
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    val palette = NeumorphicTheme.palette
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(15.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun SavedChannelCard(
    channel: SavedWhatsAppChannel,
    onOpen: () -> Unit,
    onCopyLink: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NeumorphicTheme.palette
    NeumorphicCard(
        onClick = onOpen,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.successContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = channel.inviteUrl,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                    color = palette.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NeumorphicIconButton(
                icon = Icons.Rounded.ContentCopy,
                contentDescription = "Copy channel link",
                onClick = onCopyLink,
            )
            NeumorphicIconButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = "Remove channel",
                tint = palette.error,
                onClick = onDelete,
            )
        }
        if (channel.notes.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = channel.notes,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeumorphicChip(
                text = channel.category,
                selected = true,
                tint = palette.success,
                containerColor = palette.successContainer,
            )
            NeumorphicChip(
                text = "Open in WhatsApp",
                selected = true,
                leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                onClick = onOpen,
            )
        }
    }
}
