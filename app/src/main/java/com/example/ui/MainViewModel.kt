package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentApplicationPacket
import com.example.data.AiTailorRepository
import com.example.data.ApplicationChannel
import com.example.data.ApplicationStage
import com.example.data.BaseCv
import com.example.data.CoverEmailDraft
import com.example.data.CvRepository
import com.example.data.CvVariant
import com.example.data.ExperienceRole
import com.example.data.GmailHelper
import com.example.data.JobApplication
import com.example.data.JobImageReader
import com.example.data.PdfStorageManager
import com.example.data.ScannedJobImagePost
import com.example.data.TailorTone
import com.example.data.VariantStatus
import com.example.data.WhatsAppChannelHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface UploadCvState {
    data object Idle : UploadCvState
    data object ImportingPdf : UploadCvState
    data class ParsingWithAi(val fileName: String) : UploadCvState
    data class Success(val cvId: String, val title: String) : UploadCvState
    data class Error(val message: String) : UploadCvState
}

sealed interface TailorGenerationState {
    data object Idle : TailorGenerationState
    data class Generating(val charsReceived: Int) : TailorGenerationState
    data class Success(val variantId: String) : TailorGenerationState
    data class Error(val message: String) : TailorGenerationState
}

sealed interface CoverEmailState {
    data object Idle : CoverEmailState
    data object Generating : CoverEmailState
    data class Ready(val draft: CoverEmailDraft) : CoverEmailState
    data class Error(val message: String) : CoverEmailState
}

sealed interface AgentRunState {
    data object Idle : AgentRunState
    data class Running(val stepLabel: String, val stepIndex: Int, val totalSteps: Int) : AgentRunState
    data class Ready(val packet: AgentApplicationPacket) : AgentRunState
    data class Error(val message: String) : AgentRunState
}

sealed interface JobImageParseState {
    data object Idle : JobImageParseState
    data class Scanning(val previewUri: Uri) : JobImageParseState
    data class Parsed(val result: ScannedJobImagePost, val previewUri: Uri) : JobImageParseState
    data class Error(val message: String, val previewUri: Uri? = null) : JobImageParseState
}

class MainViewModel(
    private val cvRepository: CvRepository,
    private val aiRepository: AiTailorRepository,
    val pdfManager: PdfStorageManager,
    private val jobImageReader: JobImageReader? = null,
) : ViewModel() {

    val cvsState: StateFlow<DataUiState<List<BaseCv>>> = cvRepository.observeCvs()
        .map<List<BaseCv>, DataUiState<List<BaseCv>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(DataUiState.Error(rootError.localizedMessage ?: "Failed to load saved CVs."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DataUiState.Loading,
        )

    val variantsState: StateFlow<DataUiState<List<CvVariant>>> = cvRepository.observeVariants()
        .map<List<CvVariant>, DataUiState<List<CvVariant>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(DataUiState.Error(rootError.localizedMessage ?: "Failed to load CV variants."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DataUiState.Loading,
        )

    val applicationsState: StateFlow<DataUiState<List<JobApplication>>> = cvRepository.observeApplications()
        .map<List<JobApplication>, DataUiState<List<JobApplication>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(DataUiState.Error(rootError.localizedMessage ?: "Failed to load tracked applications."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DataUiState.Loading,
        )

    private val _uploadState = MutableStateFlow<UploadCvState>(UploadCvState.Idle)
    val uploadState: StateFlow<UploadCvState> = _uploadState.asStateFlow()

    private val _tailorState = MutableStateFlow<TailorGenerationState>(TailorGenerationState.Idle)
    val tailorState: StateFlow<TailorGenerationState> = _tailorState.asStateFlow()

    private val _coverEmailState = MutableStateFlow<CoverEmailState>(CoverEmailState.Idle)
    val coverEmailState: StateFlow<CoverEmailState> = _coverEmailState.asStateFlow()

    private val _agentState = MutableStateFlow<AgentRunState>(AgentRunState.Idle)
    val agentState: StateFlow<AgentRunState> = _agentState.asStateFlow()

    private val _jobImageState = MutableStateFlow<JobImageParseState>(JobImageParseState.Idle)
    val jobImageState: StateFlow<JobImageParseState> = _jobImageState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun resetUploadState() {
        _uploadState.value = UploadCvState.Idle
    }

    fun resetTailorState() {
        _tailorState.value = TailorGenerationState.Idle
    }

    fun resetCoverEmailState() {
        _coverEmailState.value = CoverEmailState.Idle
    }

    fun resetAgentState() {
        _agentState.value = AgentRunState.Idle
    }

    fun resetJobImageState() {
        _jobImageState.value = JobImageParseState.Idle
    }

    fun parseJobPostImage(uri: Uri) {
        val reader = jobImageReader
        if (reader == null) {
            _jobImageState.value = JobImageParseState.Error(
                message = "Image scanner isn't available right now.",
                previewUri = uri,
            )
            return
        }
        viewModelScope.launch {
            _jobImageState.value = JobImageParseState.Scanning(uri)
            val encoded = reader.loadAndCompress(uri).getOrElse { err ->
                _jobImageState.value = JobImageParseState.Error(
                    message = err.localizedMessage ?: "Could not read the selected image.",
                    previewUri = uri,
                )
                return@launch
            }
            aiRepository.parseJobPostImage(encoded.bytes, encoded.mimeType)
                .onSuccess { parsed ->
                    if (parsed.jobDescription.isBlank() && parsed.jobTitle.isBlank()) {
                        _jobImageState.value = JobImageParseState.Error(
                            message = "No readable job text was found in that image. Try a clearer screenshot.",
                            previewUri = uri,
                        )
                    } else {
                        _jobImageState.value = JobImageParseState.Parsed(parsed, uri)
                        _toastMessage.value = buildString {
                            append("Job image parsed")
                            if (parsed.jobTitle.isNotBlank()) append(": ${parsed.jobTitle}")
                        }
                    }
                }
                .onFailure { err ->
                    _jobImageState.value = JobImageParseState.Error(
                        message = err.localizedMessage ?: "Failed to scan the job image. Please try again.",
                        previewUri = uri,
                    )
                }
        }
    }

    fun draftCoverEmailWithAi(variant: CvVariant, recipientEmail: String = "") {
        viewModelScope.launch {
            _coverEmailState.value = CoverEmailState.Generating
            aiRepository.generateCoverEmail(variant, recipientEmail)
                .onSuccess { draft ->
                    _coverEmailState.value = CoverEmailState.Ready(draft)
                }
                .onFailure { err ->
                    _coverEmailState.value = CoverEmailState.Error(
                        err.localizedMessage ?: "Could not draft cover email.",
                    )
                }
        }
    }

    fun importAndParsePdf(uri: Uri) {
        viewModelScope.launch {
            _uploadState.value = UploadCvState.ImportingPdf
            val importedResult = pdfManager.importPdfFromUri(uri)
            val imported = importedResult.getOrElse { err ->
                _uploadState.value = UploadCvState.Error(err.localizedMessage ?: "Could not import PDF.")
                return@launch
            }

            _uploadState.value = UploadCvState.ParsingWithAi(imported.fileName)
            val aiResult = aiRepository.parseUploadedCvPdf(imported.bytes, imported.fileName)
            val parsed = aiResult.getOrElse { err ->
                // Cleanly save the PDF metadata even if AI parsing returned an error, or surface real error?
                // Keep transparent error surfacing AND avoid silent mock fallbacks!
                pdfManager.deleteLocalFile(imported.localPath)
                _uploadState.value = UploadCvState.Error(
                    err.localizedMessage ?: "Failed to analyze PDF with AI. Please try again.",
                )
                return@launch
            }

            val saveResult = cvRepository.createBaseCv(
                title = parsed.suggestedTitle,
                fileName = imported.fileName,
                fileSizeBytes = imported.fileSizeBytes,
                pageCount = imported.pageCount.toLong(),
                localPdfPath = imported.localPath,
                contactHeader = parsed.contactHeader,
                extractedSummary = parsed.extractedSummary,
                extractedText = parsed.extractedText,
                detectedSkills = parsed.detectedSkills,
            )

            saveResult.onSuccess { id ->
                _uploadState.value = UploadCvState.Success(id, parsed.suggestedTitle)
                _toastMessage.value = "Saved \"${parsed.suggestedTitle}\""
            }.onFailure { err ->
                pdfManager.deleteLocalFile(imported.localPath)
                _uploadState.value = UploadCvState.Error(
                    err.localizedMessage ?: "Failed to save CV to cloud storage.",
                )
            }
        }
    }

    fun renameCv(cvId: String, newTitle: String) {
        viewModelScope.launch {
            cvRepository.renameBaseCv(cvId, newTitle)
                .onSuccess { _toastMessage.value = "CV renamed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Rename failed" }
        }
    }

    fun updateBaseCv(
        cvId: String,
        title: String,
        contactHeader: String,
        extractedSummary: String,
        extractedText: String,
        detectedSkills: List<String>,
        onDone: () -> Unit = {},
    ) {
        if (title.isBlank()) {
            _toastMessage.value = "CV title cannot be empty"
            return
        }
        viewModelScope.launch {
            cvRepository.updateBaseCvContent(
                cvId = cvId,
                title = title.trim(),
                contactHeader = contactHeader.trim(),
                extractedSummary = extractedSummary.trim(),
                extractedText = extractedText.trim(),
                detectedSkills = detectedSkills.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(25),
            ).onSuccess {
                _toastMessage.value = "Base CV saved to cloud"
                onDone()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save Base CV"
            }
        }
    }

    fun relinkPdfForCv(cvId: String, uri: Uri, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val imported = pdfManager.importPdfFromUri(uri).getOrElse { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not import PDF file"
                onDone(false)
                return@launch
            }
            cvRepository.relinkBaseCvPdf(
                cvId = cvId,
                localPdfPath = imported.localPath,
                fileName = imported.fileName,
                fileSizeBytes = imported.fileSizeBytes,
                pageCount = imported.pageCount.toLong(),
            ).onSuccess {
                _toastMessage.value = "Local PDF linked for offline use"
                onDone(true)
            }.onFailure { err ->
                pdfManager.deleteLocalFile(imported.localPath)
                _toastMessage.value = err.localizedMessage ?: "Failed to link PDF"
                onDone(false)
            }
        }
    }

    fun deleteCv(cv: BaseCv) {
        viewModelScope.launch {
            cvRepository.deleteBaseCv(cv.id)
                .onSuccess {
                    pdfManager.deleteLocalFile(cv.localPdfPath)
                    _toastMessage.value = "Deleted \"${cv.title}\""
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun generateTailoredVariant(
        baseCv: BaseCv,
        jobTitle: String,
        companyName: String,
        jobDescription: String,
        tone: TailorTone,
    ) {
        if (jobTitle.isBlank()) {
            _tailorState.value = TailorGenerationState.Error("Please enter the target job title.")
            return
        }
        if (jobDescription.trim().length < 20) {
            _tailorState.value = TailorGenerationState.Error("Please paste the job description (at least a few sentences).")
            return
        }

        viewModelScope.launch {
            _tailorState.value = TailorGenerationState.Generating(0)
            val localBytes = pdfManager.readBytesIfExists(baseCv.localPdfPath)
            val draftResult = aiRepository.tailorCvForJob(
                baseCv = baseCv,
                localPdfBytes = localBytes,
                jobTitle = jobTitle.trim(),
                companyName = companyName.trim(),
                jobDescription = jobDescription.trim(),
                tone = tone,
                onProgressChars = { count ->
                    _tailorState.value = TailorGenerationState.Generating(count)
                },
            )

            val draft = draftResult.getOrElse { err ->
                _tailorState.value = TailorGenerationState.Error(
                    err.localizedMessage ?: "Could not generate tailored variant.",
                )
                return@launch
            }

            val saveResult = cvRepository.createVariant(
                baseCv = baseCv,
                jobTitle = jobTitle.trim(),
                companyName = companyName.trim(),
                jobDescription = jobDescription.trim(),
                tone = tone,
                draft = draft,
            )

            saveResult.onSuccess { variantId ->
                _tailorState.value = TailorGenerationState.Success(variantId)
                _toastMessage.value = "Tailored variant created (${draft.atsMatchScore}% match)"
            }.onFailure { err ->
                _tailorState.value = TailorGenerationState.Error(
                    err.localizedMessage ?: "Generated variant, but failed to save to cloud.",
                )
            }
        }
    }

    fun runApplicationAgent(
        baseCv: BaseCv,
        jobTitle: String,
        companyName: String,
        jobDescription: String,
        tone: TailorTone,
    ) {
        if (jobTitle.isBlank()) {
            _agentState.value = AgentRunState.Error("Please enter the target job title.")
            return
        }
        if (jobDescription.trim().length < 20) {
            _agentState.value = AgentRunState.Error("Please paste the job description (at least a few sentences).")
            return
        }

        val cleanTitle = jobTitle.trim()
        val cleanCompany = companyName.trim()
        val cleanJd = jobDescription.trim()

        viewModelScope.launch {
            _agentState.value = AgentRunState.Running(
                stepLabel = "Tailoring full CV & detecting certificate pages…",
                stepIndex = 1,
                totalSteps = 4,
            )
            val localBytes = pdfManager.readBytesIfExists(baseCv.localPdfPath)
            val draft = aiRepository.tailorCvForJob(
                baseCv = baseCv,
                localPdfBytes = localBytes,
                jobTitle = cleanTitle,
                companyName = cleanCompany,
                jobDescription = cleanJd,
                tone = tone,
                onProgressChars = {},
            ).getOrElse { err ->
                _agentState.value = AgentRunState.Error(
                    err.localizedMessage ?: "Agent could not tailor CV.",
                )
                return@launch
            }

            _agentState.value = AgentRunState.Running(
                stepLabel = "Saving variant with preserved sections & certificates…",
                stepIndex = 2,
                totalSteps = 4,
            )
            val variantId = cvRepository.createVariant(
                baseCv = baseCv,
                jobTitle = cleanTitle,
                companyName = cleanCompany,
                jobDescription = cleanJd,
                tone = tone,
                draft = draft,
            ).getOrElse { err ->
                _agentState.value = AgentRunState.Error(
                    err.localizedMessage ?: "Agent tailored CV, but failed to save variant.",
                )
                return@launch
            }

            val savedVariant = CvVariant(
                id = variantId,
                baseCvId = baseCv.id,
                baseCvTitle = baseCv.title,
                jobTitle = cleanTitle,
                companyName = cleanCompany,
                jobDescription = cleanJd,
                contactHeader = baseCv.contactHeader,
                tailoredHeadline = draft.tailoredHeadline,
                tailoredSummary = draft.tailoredSummary,
                tailoredSkills = draft.tailoredSkills,
                tailoredExperience = draft.experienceRoles.map { it.encode() },
                tailoredEducation = draft.tailoredEducation,
                tailoredProjects = draft.tailoredProjects,
                tailoredCertifications = draft.tailoredCertifications,
                tailoredLanguages = draft.tailoredLanguages,
                tailoredAwards = draft.tailoredAwards,
                tailoredReferences = draft.tailoredReferences,
                attachedPageIndices = draft.certificatePageIndices.map { it.toLong() },
                atsMatchScore = draft.atsMatchScore.toLong(),
                matchedKeywords = draft.matchedKeywords,
                missingKeywords = draft.missingKeywords,
                tailorNotes = draft.tailorNotes,
                tone = tone.name,
                status = VariantStatus.READY.name,
            )

            val recruiterEmail = GmailHelper.extractEmails(cleanJd).firstOrNull().orEmpty()
            val candidateName = GmailHelper.extractCandidateName(savedVariant.contactHeader)

            _agentState.value = AgentRunState.Running(
                stepLabel = "Drafting tailored Gmail & WhatsApp application messages…",
                stepIndex = 3,
                totalSteps = 4,
            )
            val emailDraft = aiRepository.generateCoverEmail(savedVariant, recruiterEmail)
                .getOrElse {
                    CoverEmailDraft(
                        subject = GmailHelper.buildSubject(cleanTitle, cleanCompany, candidateName),
                        body = GmailHelper.buildCoverEmail(savedVariant),
                    )
                }
            val waMessage = WhatsAppChannelHelper.buildApplicationMessage(cleanTitle, cleanCompany)

            _agentState.value = AgentRunState.Running(
                stepLabel = "Preparing interview questions & pre-apply checklist…",
                stepIndex = 4,
                totalSteps = 4,
            )
            val prep = aiRepository.generateAgentInterviewPrep(savedVariant)
                .getOrNull()

            val fallbackChecklist = buildList {
                if (savedVariant.attachedPageIndices.isNotEmpty()) {
                    add("Verify ${savedVariant.attachedPageIndices.size} auto-attached certificate page(s) in the PDF.")
                } else if (baseCv.pageCount > 1L) {
                    add("Check your ${baseCv.pageCount}-page master PDF and toggle any certificate pages before sending.")
                }
                if (savedVariant.missingKeywords.isNotEmpty()) {
                    add("Review honest ways to address: ${savedVariant.missingKeywords.take(3).joinToString(", ")}.")
                }
                add("Follow up in 5 days via the Application Tracker.")
            }

            _agentState.value = AgentRunState.Ready(
                AgentApplicationPacket(
                    variant = savedVariant,
                    suggestedRecipientEmail = recruiterEmail,
                    emailSubject = emailDraft.subject,
                    emailBody = emailDraft.body,
                    whatsappMessage = waMessage,
                    interviewQuestions = prep?.interviewQuestions.orEmpty(),
                    actionChecklist = prep?.actionChecklist?.takeIf { it.isNotEmpty() } ?: fallbackChecklist,
                ),
            )
            _toastMessage.value = "Agent packet ready (${draft.atsMatchScore}% match)"
        }
    }

    fun updateVariantAttachedPages(variantId: String, pageIndices: List<Int>) {
        viewModelScope.launch {
            cvRepository.updateVariantAttachedPages(variantId, pageIndices)
                .onSuccess {
                    _toastMessage.value = if (pageIndices.isEmpty()) {
                        "No source certificate pages attached"
                    } else {
                        "Attached ${pageIndices.size} certificate page(s) to PDF"
                    }
                }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Failed to update attached pages"
                }
        }
    }

    fun updateVariant(
        variant: CvVariant,
        jobTitle: String,
        companyName: String,
        contactHeader: String,
        tailoredHeadline: String,
        tailoredSummary: String,
        tailoredSkills: List<String>,
        tailoredExperience: List<ExperienceRole>,
        tailoredEducation: String,
        tailoredProjects: String,
        tailoredCertifications: String = variant.tailoredCertifications,
        tailoredLanguages: String = variant.tailoredLanguages,
        tailoredAwards: String = variant.tailoredAwards,
        tailoredReferences: String = variant.tailoredReferences,
        tailorNotes: String,
        status: VariantStatus,
        onDone: () -> Unit = {},
    ) {
        val ats = recalculateAtsAlignment(
            variant = variant,
            headline = tailoredHeadline,
            summary = tailoredSummary,
            skills = tailoredSkills,
            roles = tailoredExperience,
            education = tailoredEducation,
            projects = tailoredProjects,
            certifications = tailoredCertifications,
            languages = tailoredLanguages,
            awards = tailoredAwards,
            references = tailoredReferences,
        )
        viewModelScope.launch {
            cvRepository.updateVariantContent(
                variantId = variant.id,
                jobTitle = jobTitle,
                companyName = companyName,
                contactHeader = contactHeader,
                tailoredHeadline = tailoredHeadline,
                tailoredSummary = tailoredSummary,
                tailoredSkills = tailoredSkills,
                tailoredExperience = tailoredExperience,
                tailoredEducation = tailoredEducation,
                tailoredProjects = tailoredProjects,
                tailorNotes = tailorNotes,
                status = status,
                atsMatchScore = ats.score,
                matchedKeywords = ats.matched,
                missingKeywords = ats.missing,
                tailoredCertifications = tailoredCertifications,
                tailoredLanguages = tailoredLanguages,
                tailoredAwards = tailoredAwards,
                tailoredReferences = tailoredReferences,
            ).onSuccess {
                _toastMessage.value = "Saved • ATS match now ${ats.score}%"
                onDone()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save changes"
            }
        }
    }

    fun duplicateVariant(source: CvVariant, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            cvRepository.duplicateVariant(source)
                .onSuccess { newId ->
                    _toastMessage.value = "Duplicated \"${source.jobTitle}\""
                    onCreated(newId)
                }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Failed to duplicate variant"
                }
        }
    }

    fun updateVariantStatus(variantId: String, status: VariantStatus) {
        viewModelScope.launch {
            cvRepository.updateVariantStatus(variantId, status)
                .onSuccess { _toastMessage.value = "Marked as ${status.label}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update status" }
        }
    }

    fun deleteVariant(variantId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            cvRepository.deleteVariant(variantId)
                .onSuccess {
                    _toastMessage.value = "Variant deleted"
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete variant" }
        }
    }

    fun logApplication(
        variantId: String = "",
        jobTitle: String,
        companyName: String,
        channel: ApplicationChannel,
        stage: ApplicationStage = ApplicationStage.SENT,
        recipientEmail: String = "",
        recipientPhone: String = "",
        subject: String = "",
        coverMessage: String = "",
        atsMatchScore: Int = 0,
        followUpDays: Int = 5,
        nextAction: String = "",
        notes: String = "",
        markVariantApplied: Boolean = true,
        onCreated: (String) -> Unit = {},
    ) {
        val now = System.currentTimeMillis()
        val dueMs = if (followUpDays > 0 && stage.isActive) now + followUpDays * GmailHelper.DAY_MS else 0L
        val defaultNext = nextAction.ifBlank {
            when {
                followUpDays > 0 && channel == ApplicationChannel.GMAIL -> "Follow up in Gmail in ${followUpDays}d"
                followUpDays > 0 && channel == ApplicationChannel.WHATSAPP -> "Follow up on WhatsApp in ${followUpDays}d"
                followUpDays > 0 -> "Check application status in ${followUpDays}d"
                else -> ""
            }
        }
        viewModelScope.launch {
            cvRepository.createApplication(
                variantId = variantId,
                jobTitle = jobTitle,
                companyName = companyName,
                channel = channel,
                stage = stage,
                recipientEmail = recipientEmail,
                recipientPhone = recipientPhone,
                subject = subject,
                coverMessage = coverMessage,
                atsMatchScore = atsMatchScore,
                appliedAtMs = now,
                followUpDueMs = dueMs,
                nextAction = defaultNext,
                notes = notes,
            ).onSuccess { newId ->
                if (markVariantApplied && variantId.isNotBlank()) {
                    cvRepository.updateVariantStatus(variantId, VariantStatus.APPLIED)
                }
                _toastMessage.value = "Tracked via ${channel.label}"
                onCreated(newId)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to save application tracker entry"
            }
        }
    }

    fun updateApplicationStage(appId: String, stage: ApplicationStage) {
        viewModelScope.launch {
            cvRepository.updateApplicationStage(appId, stage)
                .onSuccess { _toastMessage.value = "Moved to ${stage.label}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update stage" }
        }
    }

    fun updateApplicationDetails(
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
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            cvRepository.updateApplicationDetails(
                appId = appId,
                jobTitle = jobTitle,
                companyName = companyName,
                channel = channel,
                stage = stage,
                recipientEmail = recipientEmail,
                recipientPhone = recipientPhone,
                nextAction = nextAction,
                notes = notes,
                followUpDueMs = followUpDueMs,
            ).onSuccess {
                _toastMessage.value = "Application updated"
                onDone()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to update application"
            }
        }
    }

    fun recordFollowUpSent(app: JobApplication, channelLabel: String = "Gmail") {
        val nextCount = (app.followUpCount + 1L).coerceAtMost(50L)
        val nextDue = System.currentTimeMillis() + 5L * GmailHelper.DAY_MS
        viewModelScope.launch {
            cvRepository.recordApplicationFollowUp(
                appId = app.id,
                newFollowUpCount = nextCount,
                nextFollowUpDueMs = nextDue,
                nextAction = "Follow-up #$nextCount sent via $channelLabel",
            ).onSuccess {
                _toastMessage.value = "Follow-up #$nextCount logged"
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to record follow-up"
            }
        }
    }

    fun deleteApplication(appId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            cvRepository.deleteApplication(appId)
                .onSuccess {
                    _toastMessage.value = "Application removed"
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to remove application" }
        }
    }
}

data class AtsAlignmentResult(
    val score: Int,
    val matched: List<String>,
    val missing: List<String>,
)

/**
 * Deterministic 100% offline ATS keyword re-scorer.
 * Evaluates all tracked keywords from the variant's original AI analysis against the edited
 * resume text so users get instant feedback when adding missing skills or editing bullets.
 */
internal fun recalculateAtsAlignment(
    variant: CvVariant,
    headline: String,
    summary: String,
    skills: List<String>,
    roles: List<ExperienceRole>,
    education: String,
    projects: String,
    certifications: String = variant.tailoredCertifications,
    languages: String = variant.tailoredLanguages,
    awards: String = variant.tailoredAwards,
    references: String = variant.tailoredReferences,
): AtsAlignmentResult {
    val trackedKeywords = (variant.matchedKeywords + variant.missingKeywords)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(20)
    if (trackedKeywords.isEmpty()) {
        return AtsAlignmentResult(
            score = variant.atsMatchScore.toInt().coerceIn(0, 100),
            matched = variant.matchedKeywords,
            missing = variant.missingKeywords,
        )
    }

    val corpus = buildString {
        append(headline).append(' ')
        append(summary).append(' ')
        append(skills.joinToString(" ")).append(' ')
        roles.forEach { role ->
            append(role.role).append(' ')
            append(role.company).append(' ')
            append(role.bullets.joinToString(" ")).append(' ')
        }
        append(education).append(' ')
        append(projects).append(' ')
        append(certifications).append(' ')
        append(languages).append(' ')
        append(awards).append(' ')
        append(references)
    }.lowercase()

    val matched = mutableListOf<String>()
    val missing = mutableListOf<String>()
    trackedKeywords.forEach { keyword ->
        val needle = keyword.lowercase()
        val found = if (needle.length <= 3) {
            Regex("\\b${Regex.escape(needle)}\\b").containsMatchIn(corpus)
        } else {
            corpus.contains(needle)
        }
        if (found) matched.add(keyword) else missing.add(keyword)
    }

    val ratio = matched.size.toFloat() / trackedKeywords.size.toFloat()
    val score = (ratio * 100f).toInt().coerceIn(0, 100)
    return AtsAlignmentResult(score = score, matched = matched, missing = missing)
}
