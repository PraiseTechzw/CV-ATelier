package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ThemePreferences
import com.example.core.configureAppCheck
import com.example.data.AiTailorRepository
import com.example.data.ApplicationChannel
import com.example.data.BaseCv
import com.example.data.CertificateAttachmentsStore
import com.example.data.CvRepository
import com.example.data.CvVariant
import com.example.data.GmailHelper
import com.example.data.JobImageReader
import com.example.data.PdfStorageManager
import com.example.data.WhatsAppChannelHelper
import com.example.ui.AgentPacketSheet
import com.example.ui.AgentRunState
import com.example.ui.ApplicationsTrackerScreen
import com.example.ui.Atelier3DSplashScreen
import com.example.ui.AuthScreen
import com.example.ui.DataUiState
import com.example.ui.MainViewModel
import com.example.ui.PdfPreviewScreen
import com.example.ui.TailorStudioScreen
import com.example.ui.VariantDetailScreen
import com.example.ui.VariantsScreen
import com.example.ui.VaultScreen
import com.example.ui.WhatsAppChannelsScreen
import com.example.ui.signOutUser
import com.example.ui.theme.CVAtelierTheme
import com.example.ui.theme.NeumorphicNavItem
import com.example.ui.theme.NeumorphicNavigationBar
import com.example.ui.theme.NeumorphicSurface
import com.example.ui.theme.NeumorphicTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val incomingSharedPdf = mutableStateOf<Uri?>(null)
    private val incomingSharedJobText = mutableStateOf<String?>(null)
    private val incomingSharedJobImage = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        handleIncomingShareIntent(intent)

        enableEdgeToEdge()

        val themePrefs = ThemePreferences(applicationContext)

        setContent {
            val systemDark = isSystemInDarkTheme()
            val darkOverride by themePrefs.darkModeOverride.collectAsState(initial = null)
            val isDark = darkOverride ?: systemDark
            val scope = rememberCoroutineScope()

            val sharedPdfUri by incomingSharedPdf
            val sharedJobText by incomingSharedJobText
            val sharedJobImageUri by incomingSharedJobImage
            var showSplash by rememberSaveable { mutableStateOf(true) }

            CVAtelierTheme(darkTheme = isDark) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppContent(
                        isDark = isDark,
                        onToggleTheme = {
                            scope.launch { themePrefs.setDarkMode(!isDark) }
                        },
                        sharedPdfUri = sharedPdfUri,
                        sharedJobText = sharedJobText,
                        sharedJobImageUri = sharedJobImageUri,
                        onConsumeSharedPdf = { incomingSharedPdf.value = null },
                        onConsumeSharedJobText = { incomingSharedJobText.value = null },
                        onConsumeSharedJobImage = { incomingSharedJobImage.value = null },
                    )
                    if (showSplash) {
                        Atelier3DSplashScreen(
                            onFinished = { showSplash = false },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val dataUri = intent.data
                if (dataUri != null && (intent.type == "application/pdf" || dataUri.toString().endsWith(".pdf", ignoreCase = true))) {
                    incomingSharedPdf.value = dataUri
                }
            }
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                if (type == "application/pdf") {
                    val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                    }
                    if (streamUri != null) {
                        incomingSharedPdf.value = streamUri
                    }
                } else if (type.startsWith("image/")) {
                    val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                    }
                    if (streamUri != null) {
                        incomingSharedJobImage.value = streamUri
                    }
                } else if (type.startsWith("text/")) {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.take(MAX_SHARED_TEXT_CHARS)
                    if (!text.isNullOrBlank()) {
                        incomingSharedJobText.value = text
                    }
                }
            }
        }
    }

    companion object {
        private const val MAX_SHARED_TEXT_CHARS = 15_000
    }
}

@Composable
private fun AppContent(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    sharedPdfUri: Uri?,
    sharedJobText: String?,
    sharedJobImageUri: Uri?,
    onConsumeSharedPdf: () -> Unit,
    onConsumeSharedJobText: () -> Unit,
    onConsumeSharedJobImage: () -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val pendingShareNotice = when {
        sharedPdfUri != null -> "Shared PDF ready — sign in to save it to your CV Vault."
        sharedJobImageUri != null -> "Shared job image ready — sign in to scan and tailor your CV."
        !sharedJobText.isNullOrBlank() -> "Shared job description ready — sign in to tailor your CV."
        else -> null
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            isDark = isDark,
            onToggleTheme = onToggleTheme,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            pendingShareNotice = pendingShareNotice,
        )
    } else {
        val uid = signedInUser.uid
        key(uid) {
            AuthenticatedApp(
                currentUserId = uid,
                displayName = signedInUser.displayName.orEmpty(),
                isDark = isDark,
                onToggleTheme = onToggleTheme,
                sharedPdfUri = sharedPdfUri,
                sharedJobText = sharedJobText,
                sharedJobImageUri = sharedJobImageUri,
                onConsumeSharedPdf = onConsumeSharedPdf,
                onConsumeSharedJobText = onConsumeSharedJobText,
                onConsumeSharedJobImage = onConsumeSharedJobImage,
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    currentUserId: String,
    displayName: String,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    sharedPdfUri: Uri?,
    sharedJobText: String?,
    sharedJobImageUri: Uri?,
    onConsumeSharedPdf: () -> Unit,
    onConsumeSharedJobText: () -> Unit,
    onConsumeSharedJobImage: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    cvRepository = CvRepository(context.applicationContext),
                    aiRepository = AiTailorRepository(),
                    pdfManager = PdfStorageManager(context.applicationContext),
                    jobImageReader = JobImageReader(context.applicationContext),
                )
            }
        },
    )

    val certStore = remember(context) { CertificateAttachmentsStore(context.applicationContext) }

    val cvsState by viewModel.cvsState.collectAsStateWithLifecycle()
    val variantsState by viewModel.variantsState.collectAsStateWithLifecycle()
    val applicationsState by viewModel.applicationsState.collectAsStateWithLifecycle()
    val uploadState by viewModel.uploadState.collectAsStateWithLifecycle()
    val tailorState by viewModel.tailorState.collectAsStateWithLifecycle()
    val coverEmailState by viewModel.coverEmailState.collectAsStateWithLifecycle()
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val jobImageState by viewModel.jobImageState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeToast()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var preselectedCvForTailor by remember { mutableStateOf<String?>(null) }
    var incomingJobTextForTailor by remember { mutableStateOf<String?>(null) }
    var variantsFilterCvId by remember { mutableStateOf<String?>(null) }
    var variantsFilterCvTitle by remember { mutableStateOf<String?>(null) }

    var previewCvId by remember { mutableStateOf<String?>(null) }
    var activeVariantId by remember { mutableStateOf<String?>(null) }
    var showWhatsAppChannels by remember { mutableStateOf(false) }
    var prefillChannelUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sharedPdfUri) {
        if (sharedPdfUri != null) {
            selectedTab = 0
            previewCvId = null
            activeVariantId = null
            showWhatsAppChannels = false
            viewModel.importAndParsePdf(sharedPdfUri)
            onConsumeSharedPdf()
        }
    }

    LaunchedEffect(sharedJobText) {
        if (!sharedJobText.isNullOrBlank()) {
            val parsed = WhatsAppChannelHelper.parseWhatsAppJobPost(sharedJobText)
            previewCvId = null
            activeVariantId = null
            if (parsed.isPureChannelLink && parsed.detectedChannelUrl != null) {
                prefillChannelUrl = parsed.detectedChannelUrl
                showWhatsAppChannels = true
            } else {
                showWhatsAppChannels = false
                incomingJobTextForTailor = sharedJobText
                selectedTab = 1
            }
            onConsumeSharedJobText()
        }
    }

    LaunchedEffect(sharedJobImageUri) {
        if (sharedJobImageUri != null) {
            previewCvId = null
            activeVariantId = null
            showWhatsAppChannels = false
            selectedTab = 1
            viewModel.parseJobPostImage(sharedJobImageUri)
            onConsumeSharedJobImage()
        }
    }

    val cvs = (cvsState as? DataUiState.Success)?.data.orEmpty()
    val variants = (variantsState as? DataUiState.Success)?.data.orEmpty()
    val applications = (applicationsState as? DataUiState.Success)?.data.orEmpty()

    val previewCv: BaseCv? = cvs.firstOrNull { it.id == previewCvId }
    val activeVariant: CvVariant? = variants.firstOrNull { it.id == activeVariantId }
    val candidateName = remember(cvs, displayName) {
        cvs.firstOrNull()?.contactHeader?.let { GmailHelper.extractCandidateName(it) }
            ?.takeIf { it.isNotBlank() } ?: displayName
    }

    val palette = NeumorphicTheme.palette

    if (activeVariant != null) {
        val linkedApp = applications.firstOrNull { it.variantId == activeVariant.id }
        val sourceCv = cvs.firstOrNull { it.id == activeVariant.baseCvId }
        VariantDetailScreen(
            variant = activeVariant,
            pdfManager = viewModel.pdfManager,
            sourcePdfPath = sourceCv?.localPdfPath.orEmpty(),
            sourcePageCount = sourceCv?.pageCount?.toInt() ?: 0,
            certStore = certStore,
            onUpdateAttachedPages = { nextPages ->
                viewModel.updateVariantAttachedPages(activeVariant.id, nextPages)
            },
            onBack = { activeVariantId = null },
            onSaveChanges = { jobTitle, company, contact, headline, summary, skills, roles, edu, proj, certs, langs, awards, refs, notes, status ->
                viewModel.updateVariant(
                    variant = activeVariant,
                    jobTitle = jobTitle,
                    companyName = company,
                    contactHeader = contact,
                    tailoredHeadline = headline,
                    tailoredSummary = summary,
                    tailoredSkills = skills,
                    tailoredExperience = roles,
                    tailoredEducation = edu,
                    tailoredProjects = proj,
                    tailoredCertifications = certs,
                    tailoredLanguages = langs,
                    tailoredAwards = awards,
                    tailoredReferences = refs,
                    tailorNotes = notes,
                    status = status,
                )
            },
            onStatusChange = { status -> viewModel.updateVariantStatus(activeVariant.id, status) },
            onDuplicate = {
                viewModel.duplicateVariant(activeVariant) { newId ->
                    activeVariantId = newId
                }
            },
            onDelete = {
                viewModel.deleteVariant(activeVariant.id) { activeVariantId = null }
            },
            coverEmailState = coverEmailState,
            linkedApplication = linkedApp,
            onDraftCoverEmail = { recipient -> viewModel.draftCoverEmailWithAi(activeVariant, recipient) },
            onResetCoverEmail = { viewModel.resetCoverEmailState() },
            onLogApplication = { recipient, subject, coverMsg, followUpDays, channel ->
                viewModel.logApplication(
                    variantId = activeVariant.id,
                    jobTitle = activeVariant.jobTitle,
                    companyName = activeVariant.companyName,
                    channel = channel,
                    recipientEmail = recipient,
                    subject = subject,
                    coverMessage = coverMsg,
                    atsMatchScore = activeVariant.atsMatchScore.toInt(),
                    followUpDays = followUpDays,
                    markVariantApplied = true,
                )
            },
            onOpenTracker = {
                activeVariantId = null
                selectedTab = 3
            },
        )
        return
    }

    if (previewCv != null) {
        PdfPreviewScreen(
            cv = previewCv,
            pdfManager = viewModel.pdfManager,
            onBack = { previewCvId = null },
            onTailorClick = {
                preselectedCvForTailor = previewCv.id
                previewCvId = null
                selectedTab = 1
            },
            onUpdateBaseCv = { title, contact, summary, text, skills, onDone ->
                viewModel.updateBaseCv(
                    cvId = previewCv.id,
                    title = title,
                    contactHeader = contact,
                    extractedSummary = summary,
                    extractedText = text,
                    detectedSkills = skills,
                    onDone = onDone,
                )
            },
            onRelinkPdf = { uri, onDone ->
                viewModel.relinkPdfForCv(previewCv.id, uri, onDone)
            },
        )
        return
    }

    if (showWhatsAppChannels) {
        WhatsAppChannelsScreen(
            prefillChannelUrl = prefillChannelUrl,
            onConsumePrefillUrl = { prefillChannelUrl = null },
            onBack = { showWhatsAppChannels = false },
            onImportJobPostToTailor = { rawJobPost ->
                incomingJobTextForTailor = rawJobPost
                showWhatsAppChannels = false
                selectedTab = 1
            },
        )
        return
    }

    val navItems = remember {
        listOf(
            NeumorphicNavItem(
                label = "My CVs",
                selectedIcon = Icons.Rounded.FolderCopy,
                unselectedIcon = Icons.Outlined.FolderCopy,
                testTag = "nav_tab_vault",
            ),
            NeumorphicNavItem(
                label = "Tailor",
                selectedIcon = Icons.Rounded.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                testTag = "nav_tab_tailor",
            ),
            NeumorphicNavItem(
                label = "Variants",
                selectedIcon = Icons.Rounded.Layers,
                unselectedIcon = Icons.Outlined.Layers,
                testTag = "nav_tab_variants",
            ),
            NeumorphicNavItem(
                label = "Tracker",
                selectedIcon = Icons.Rounded.TrackChanges,
                unselectedIcon = Icons.Outlined.TrackChanges,
                testTag = "nav_tab_tracker",
            ),
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        val useSideRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = palette.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useSideRail) {
                    NeumorphicNavigationBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onItemSelected = { selectedTab = it },
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding()),
            ) {
                if (useSideRail) {
                    AdaptiveNeumorphicRail(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onItemSelected = { selectedTab = it },
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val forward = targetState >= initialState
                            val enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { w ->
                                    if (forward) w / 14 else -w / 14
                                }
                            val exit = fadeOut(tween(150)) +
                                slideOutHorizontally(tween(180)) { w ->
                                    if (forward) -w / 18 else w / 18
                                }
                            enter togetherWith exit
                        },
                        label = "main_tab_transition",
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 960.dp)
                            .fillMaxWidth(),
                    ) { tabIndex ->
                        when (tabIndex) {
                            0 -> VaultScreen(
                                userDisplayName = displayName,
                                cvsState = cvsState,
                                variantsState = variantsState,
                                uploadState = uploadState,
                                isDark = isDark,
                                onToggleTheme = onToggleTheme,
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                },
                                onPdfSelected = { uri -> viewModel.importAndParsePdf(uri) },
                                onDismissUploadBanner = { viewModel.resetUploadState() },
                                onPreviewCv = { cv -> previewCvId = cv.id },
                                onTailorFromCv = { cv ->
                                    preselectedCvForTailor = cv.id
                                    selectedTab = 1
                                },
                                onRenameCv = { cv, newTitle -> viewModel.renameCv(cv.id, newTitle) },
                                onDeleteCv = { cv -> viewModel.deleteCv(cv) },
                                onViewVariantsForCv = { cv ->
                                    variantsFilterCvId = cv.id
                                    variantsFilterCvTitle = cv.title
                                    selectedTab = 2
                                },
                                onOpenWhatsAppChannels = { showWhatsAppChannels = true },
                                onOpenTracker = { selectedTab = 3 },
                            )

                            1 -> TailorStudioScreen(
                                cvsState = cvsState,
                                preselectedCvId = preselectedCvForTailor,
                                sharedJobText = incomingJobTextForTailor,
                                onConsumeSharedJobText = { incomingJobTextForTailor = null },
                                onOpenWhatsAppChannels = { showWhatsAppChannels = true },
                                tailorState = tailorState,
                                onGenerate = { baseCv, title, company, jd, tone ->
                                    viewModel.generateTailoredVariant(baseCv, title, company, jd, tone)
                                },
                                onNavigateToUpload = { selectedTab = 0 },
                                onVariantCreated = { newId ->
                                    activeVariantId = newId
                                    selectedTab = 2
                                },
                                onResetTailorState = { viewModel.resetTailorState() },
                                agentState = agentState,
                                onRunAgent = { baseCv, title, company, jd, tone ->
                                    viewModel.runApplicationAgent(baseCv, title, company, jd, tone)
                                },
                                onResetAgentState = { viewModel.resetAgentState() },
                                jobImageState = jobImageState,
                                onScanJobImage = { uri -> viewModel.parseJobPostImage(uri) },
                                onResetJobImageState = { viewModel.resetJobImageState() },
                            )

                            2 -> VariantsScreen(
                                variantsState = variantsState,
                                baseCvFilterId = variantsFilterCvId,
                                baseCvFilterTitle = variantsFilterCvTitle,
                                onClearBaseCvFilter = {
                                    variantsFilterCvId = null
                                    variantsFilterCvTitle = null
                                },
                                onOpenVariant = { variant -> activeVariantId = variant.id },
                                onCreateVariantClick = { selectedTab = 1 },
                            )

                            3 -> ApplicationsTrackerScreen(
                                applicationsState = applicationsState,
                                candidateName = candidateName,
                                onCreateManualApplication = { title, company, channel, stage, email, phone, nextAction, notes, followUpDays ->
                                    viewModel.logApplication(
                                        jobTitle = title,
                                        companyName = company,
                                        channel = channel,
                                        stage = stage,
                                        recipientEmail = email,
                                        recipientPhone = phone,
                                        followUpDays = followUpDays,
                                        nextAction = nextAction,
                                        notes = notes,
                                        markVariantApplied = false,
                                    )
                                },
                                onUpdateDetails = { id, title, company, channel, stage, email, phone, nextAction, notes, dueMs ->
                                    viewModel.updateApplicationDetails(
                                        appId = id,
                                        jobTitle = title,
                                        companyName = company,
                                        channel = channel,
                                        stage = stage,
                                        recipientEmail = email,
                                        recipientPhone = phone,
                                        nextAction = nextAction,
                                        notes = notes,
                                        followUpDueMs = dueMs,
                                    )
                                },
                                onQuickStageChange = { id, stage ->
                                    viewModel.updateApplicationStage(id, stage)
                                },
                                onRecordFollowUp = { app, label ->
                                    viewModel.recordFollowUpSent(app, label)
                                },
                                onDeleteApplication = { id ->
                                    viewModel.deleteApplication(id)
                                },
                                onOpenLinkedVariant = { variantId ->
                                    activeVariantId = variantId
                                },
                                onNotify = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                            )
                        }
                    }
                }
            }
        }

        val readyPacket = (agentState as? AgentRunState.Ready)?.packet
        if (readyPacket != null) {
            val packetSourceCv = cvs.firstOrNull { it.id == readyPacket.variant.baseCvId }
            val packetExtras = remember(readyPacket.variant.id, certStore) {
                certStore.listAttachments(readyPacket.variant.id).map { it.file }
            }
            AgentPacketSheet(
                packet = readyPacket,
                sourcePdfPath = packetSourceCv?.localPdfPath.orEmpty(),
                extraCertFiles = packetExtras,
                pdfManager = viewModel.pdfManager,
                onApproveSendGmail = { recipient, subject, body, channel ->
                    viewModel.logApplication(
                        variantId = readyPacket.variant.id,
                        jobTitle = readyPacket.variant.jobTitle,
                        companyName = readyPacket.variant.companyName,
                        channel = channel,
                        recipientEmail = recipient,
                        subject = subject,
                        coverMessage = body,
                        atsMatchScore = readyPacket.variant.atsMatchScore.toInt(),
                        followUpDays = 5,
                        markVariantApplied = true,
                    )
                },
                onApproveSendWhatsApp = { waMessage ->
                    viewModel.logApplication(
                        variantId = readyPacket.variant.id,
                        jobTitle = readyPacket.variant.jobTitle,
                        companyName = readyPacket.variant.companyName,
                        channel = ApplicationChannel.WHATSAPP,
                        coverMessage = waMessage,
                        atsMatchScore = readyPacket.variant.atsMatchScore.toInt(),
                        followUpDays = 5,
                        markVariantApplied = true,
                    )
                },
                onInspectVariant = { variantId ->
                    viewModel.resetAgentState()
                    activeVariantId = variantId
                    selectedTab = 2
                },
                onDismiss = { viewModel.resetAgentState() },
                onNotify = { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                },
            )
        }
    }
}

@Composable
private fun AdaptiveNeumorphicRail(
    items: List<NeumorphicNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
) {
    val palette = NeumorphicTheme.palette
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(104.dp)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NeumorphicSurface(
            cornerRadius = 26.dp,
            elevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    com.example.ui.theme.NeumorphicIconButton(
                        icon = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                        selected = selected,
                        onClick = { onItemSelected(index) },
                        testTag = item.testTag,
                    )
                }
            }
        }
    }
}
