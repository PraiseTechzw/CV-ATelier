package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

object CvFieldLimits {
    const val TITLE_MAX = 120
    const val FILE_NAME_MAX = 160
    const val PATH_MAX = 400
    const val CONTACT_MAX = 500
    const val SUMMARY_MAX = 2500
    const val EXTRACTED_TEXT_MAX = 24000
    const val SKILLS_MAX_COUNT = 25
    const val SKILL_MAX_LEN = 60
    const val JOB_TITLE_MAX = 120
    const val COMPANY_MAX = 120
    const val JD_MAX = 10000
    const val HEADLINE_MAX = 180
    const val EXP_MAX_COUNT = 12
    const val EXP_ENTRY_MAX = 1800
    const val EDU_MAX = 2500
    const val PROJECTS_MAX = 3000
    const val KEYWORDS_MAX_COUNT = 20
    const val NOTES_MAX = 2000
    const val EMAIL_MAX = 254
    const val PHONE_MAX = 40
    const val SUBJECT_MAX = 200
    const val COVER_MSG_MAX = 6000
    const val NEXT_ACTION_MAX = 200
    const val APP_NOTES_MAX = 3000
    const val CERTS_MAX = 2500
    const val LANGUAGES_MAX = 600
    const val AWARDS_MAX = 1500
    const val REFERENCES_MAX = 1500
    const val ATTACHED_PAGES_MAX = 25
}

class CvRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeCvs(): Flow<List<BaseCv>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/cvs"
        emitAll(
            db.collection("users").document(uid).collection("cvs")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BaseCv::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeVariants(): Flow<List<CvVariant>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/variants"
        emitAll(
            db.collection("users").document(uid).collection("variants")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CvVariant::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun createBaseCv(
        title: String,
        fileName: String,
        fileSizeBytes: Long,
        pageCount: Long,
        localPdfPath: String,
        contactHeader: String,
        extractedSummary: String,
        extractedText: String,
        detectedSkills: List<String>,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cvs"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "My Resume" }.take(CvFieldLimits.TITLE_MAX)
            val cleanFileName = fileName.trim().ifBlank { "resume.pdf" }.take(CvFieldLimits.FILE_NAME_MAX)
            val cleanSkills = detectedSkills.map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(CvFieldLimits.SKILLS_MAX_COUNT)

            val docRef = db.collection("users").document(uid).collection("cvs").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "fileName" to cleanFileName,
                "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                "pageCount" to pageCount.coerceAtLeast(1L),
                "localPdfPath" to localPdfPath.take(CvFieldLimits.PATH_MAX),
                "contactHeader" to contactHeader.trim().take(CvFieldLimits.CONTACT_MAX),
                "extractedSummary" to extractedSummary.trim().take(CvFieldLimits.SUMMARY_MAX),
                "extractedText" to extractedText.trim().take(CvFieldLimits.EXTRACTED_TEXT_MAX),
                "detectedSkills" to cleanSkills,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameBaseCv(cvId: String, newTitle: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cvs/$cvId"
        return try {
            val uid = requireUserId()
            require(cvId.isNotBlank()) { "CV ID cannot be blank" }
            val cleanTitle = newTitle.trim().take(CvFieldLimits.TITLE_MAX)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
            val docRef = db.collection("users").document(uid).collection("cvs").document(cvId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBaseCvContent(
        cvId: String,
        title: String,
        contactHeader: String,
        extractedSummary: String,
        extractedText: String,
        detectedSkills: List<String>,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cvs/$cvId"
        return try {
            val uid = requireUserId()
            require(cvId.isNotBlank()) { "CV ID cannot be blank" }
            val cleanTitle = title.trim().take(CvFieldLimits.TITLE_MAX)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
            val cleanSkills = detectedSkills
                .map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(CvFieldLimits.SKILLS_MAX_COUNT)
            val docRef = db.collection("users").document(uid).collection("cvs").document(cvId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "contactHeader" to contactHeader.trim().take(CvFieldLimits.CONTACT_MAX),
                    "extractedSummary" to extractedSummary.trim().take(CvFieldLimits.SUMMARY_MAX),
                    "extractedText" to extractedText.trim().take(CvFieldLimits.EXTRACTED_TEXT_MAX),
                    "detectedSkills" to cleanSkills,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun relinkBaseCvPdf(
        cvId: String,
        localPdfPath: String,
        fileName: String,
        fileSizeBytes: Long,
        pageCount: Long,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cvs/$cvId"
        return try {
            val uid = requireUserId()
            require(cvId.isNotBlank()) { "CV ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("cvs").document(cvId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "localPdfPath" to localPdfPath.take(CvFieldLimits.PATH_MAX),
                    "fileName" to fileName.trim().ifBlank { "resume.pdf" }.take(CvFieldLimits.FILE_NAME_MAX),
                    "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                    "pageCount" to pageCount.coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBaseCv(cvId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cvs/$cvId"
        return try {
            val uid = requireUserId()
            require(cvId.isNotBlank()) { "CV ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("cvs").document(cvId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createVariant(
        baseCv: BaseCv,
        jobTitle: String,
        companyName: String,
        jobDescription: String,
        tone: TailorTone,
        draft: TailoredCvDraft,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/variants"
        return try {
            val uid = requireUserId()
            val cleanJobTitle = jobTitle.trim().take(CvFieldLimits.JOB_TITLE_MAX)
            require(cleanJobTitle.isNotEmpty()) { "Job title is required" }

            val docRef = db.collection("users").document(uid).collection("variants").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "baseCvId" to baseCv.id.take(128),
                "baseCvTitle" to baseCv.title.trim().take(CvFieldLimits.TITLE_MAX),
                "jobTitle" to cleanJobTitle,
                "companyName" to companyName.trim().take(CvFieldLimits.COMPANY_MAX),
                "jobDescription" to jobDescription.trim().take(CvFieldLimits.JD_MAX),
                "contactHeader" to baseCv.contactHeader.trim().take(CvFieldLimits.CONTACT_MAX),
                "tailoredHeadline" to draft.tailoredHeadline.trim().take(CvFieldLimits.HEADLINE_MAX),
                "tailoredSummary" to draft.tailoredSummary.trim().take(CvFieldLimits.SUMMARY_MAX),
                "tailoredSkills" to draft.tailoredSkills
                    .map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(CvFieldLimits.SKILLS_MAX_COUNT),
                "tailoredExperience" to draft.experienceRoles
                    .map { it.encode().take(CvFieldLimits.EXP_ENTRY_MAX) }
                    .filter { it.isNotEmpty() }
                    .take(CvFieldLimits.EXP_MAX_COUNT),
                "tailoredEducation" to draft.tailoredEducation.trim().take(CvFieldLimits.EDU_MAX),
                "tailoredProjects" to draft.tailoredProjects.trim().take(CvFieldLimits.PROJECTS_MAX),
                "tailoredCertifications" to draft.tailoredCertifications.trim().take(CvFieldLimits.CERTS_MAX),
                "tailoredLanguages" to draft.tailoredLanguages.trim().take(CvFieldLimits.LANGUAGES_MAX),
                "tailoredAwards" to draft.tailoredAwards.trim().take(CvFieldLimits.AWARDS_MAX),
                "tailoredReferences" to draft.tailoredReferences.trim().take(CvFieldLimits.REFERENCES_MAX),
                "attachedPageIndices" to draft.certificatePageIndices
                    .filter { it >= 0 }
                    .distinct()
                    .sorted()
                    .take(CvFieldLimits.ATTACHED_PAGES_MAX)
                    .map { it.toLong() },
                "atsMatchScore" to draft.atsMatchScore.coerceIn(0, 100).toLong(),
                "matchedKeywords" to draft.matchedKeywords
                    .map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(CvFieldLimits.KEYWORDS_MAX_COUNT),
                "missingKeywords" to draft.missingKeywords
                    .map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(CvFieldLimits.KEYWORDS_MAX_COUNT),
                "tailorNotes" to draft.tailorNotes.trim().take(CvFieldLimits.NOTES_MAX),
                "tone" to tone.name,
                "status" to VariantStatus.READY.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun duplicateVariant(source: CvVariant): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/variants"
        return try {
            val uid = requireUserId()
            val copyTitle = "${source.jobTitle} (Copy)".take(CvFieldLimits.JOB_TITLE_MAX)
            val docRef = db.collection("users").document(uid).collection("variants").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "baseCvId" to source.baseCvId.take(128),
                "baseCvTitle" to source.baseCvTitle.trim().take(CvFieldLimits.TITLE_MAX),
                "jobTitle" to copyTitle,
                "companyName" to source.companyName.trim().take(CvFieldLimits.COMPANY_MAX),
                "jobDescription" to source.jobDescription.trim().take(CvFieldLimits.JD_MAX),
                "contactHeader" to source.contactHeader.trim().take(CvFieldLimits.CONTACT_MAX),
                "tailoredHeadline" to source.tailoredHeadline.trim().take(CvFieldLimits.HEADLINE_MAX),
                "tailoredSummary" to source.tailoredSummary.trim().take(CvFieldLimits.SUMMARY_MAX),
                "tailoredSkills" to source.tailoredSkills.take(CvFieldLimits.SKILLS_MAX_COUNT),
                "tailoredExperience" to source.tailoredExperience.take(CvFieldLimits.EXP_MAX_COUNT),
                "tailoredEducation" to source.tailoredEducation.trim().take(CvFieldLimits.EDU_MAX),
                "tailoredProjects" to source.tailoredProjects.trim().take(CvFieldLimits.PROJECTS_MAX),
                "tailoredCertifications" to source.tailoredCertifications.trim().take(CvFieldLimits.CERTS_MAX),
                "tailoredLanguages" to source.tailoredLanguages.trim().take(CvFieldLimits.LANGUAGES_MAX),
                "tailoredAwards" to source.tailoredAwards.trim().take(CvFieldLimits.AWARDS_MAX),
                "tailoredReferences" to source.tailoredReferences.trim().take(CvFieldLimits.REFERENCES_MAX),
                "attachedPageIndices" to source.attachedPageIndices.filter { it >= 0L }.distinct().sorted().take(CvFieldLimits.ATTACHED_PAGES_MAX),
                "atsMatchScore" to source.atsMatchScore.coerceIn(0L, 100L),
                "matchedKeywords" to source.matchedKeywords.take(CvFieldLimits.KEYWORDS_MAX_COUNT),
                "missingKeywords" to source.missingKeywords.take(CvFieldLimits.KEYWORDS_MAX_COUNT),
                "tailorNotes" to source.tailorNotes.trim().take(CvFieldLimits.NOTES_MAX),
                "tone" to TailorTone.safeFrom(source.tone).name,
                "status" to VariantStatus.DRAFT.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVariantContent(
        variantId: String,
        jobTitle: String,
        companyName: String,
        contactHeader: String,
        tailoredHeadline: String,
        tailoredSummary: String,
        tailoredSkills: List<String>,
        tailoredExperience: List<ExperienceRole>,
        tailoredEducation: String,
        tailoredProjects: String,
        tailorNotes: String,
        status: VariantStatus,
        atsMatchScore: Int? = null,
        matchedKeywords: List<String>? = null,
        missingKeywords: List<String>? = null,
        tailoredCertifications: String = "",
        tailoredLanguages: String = "",
        tailoredAwards: String = "",
        tailoredReferences: String = "",
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/variants/$variantId"
        return try {
            val uid = requireUserId()
            require(variantId.isNotBlank()) { "Variant ID cannot be blank" }
            val cleanJobTitle = jobTitle.trim().take(CvFieldLimits.JOB_TITLE_MAX)
            require(cleanJobTitle.isNotEmpty()) { "Job title cannot be empty" }

            val docRef = db.collection("users").document(uid).collection("variants").document(variantId)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any>(
                "jobTitle" to cleanJobTitle,
                "companyName" to companyName.trim().take(CvFieldLimits.COMPANY_MAX),
                "contactHeader" to contactHeader.trim().take(CvFieldLimits.CONTACT_MAX),
                "tailoredHeadline" to tailoredHeadline.trim().take(CvFieldLimits.HEADLINE_MAX),
                "tailoredSummary" to tailoredSummary.trim().take(CvFieldLimits.SUMMARY_MAX),
                "tailoredSkills" to tailoredSkills
                    .map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(CvFieldLimits.SKILLS_MAX_COUNT),
                "tailoredExperience" to tailoredExperience
                    .map { it.encode().take(CvFieldLimits.EXP_ENTRY_MAX) }
                    .filter { it.isNotEmpty() }
                    .take(CvFieldLimits.EXP_MAX_COUNT),
                "tailoredEducation" to tailoredEducation.trim().take(CvFieldLimits.EDU_MAX),
                "tailoredProjects" to tailoredProjects.trim().take(CvFieldLimits.PROJECTS_MAX),
                "tailoredCertifications" to tailoredCertifications.trim().take(CvFieldLimits.CERTS_MAX),
                "tailoredLanguages" to tailoredLanguages.trim().take(CvFieldLimits.LANGUAGES_MAX),
                "tailoredAwards" to tailoredAwards.trim().take(CvFieldLimits.AWARDS_MAX),
                "tailoredReferences" to tailoredReferences.trim().take(CvFieldLimits.REFERENCES_MAX),
                "tailorNotes" to tailorNotes.trim().take(CvFieldLimits.NOTES_MAX),
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (atsMatchScore != null && matchedKeywords != null && missingKeywords != null) {
                updates["atsMatchScore"] = atsMatchScore.coerceIn(0, 100).toLong()
                updates["matchedKeywords"] = matchedKeywords
                    .map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(CvFieldLimits.KEYWORDS_MAX_COUNT)
                updates["missingKeywords"] = missingKeywords
                    .map { it.trim().take(CvFieldLimits.SKILL_MAX_LEN) }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(CvFieldLimits.KEYWORDS_MAX_COUNT)
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVariantAttachedPages(variantId: String, pageIndices: List<Int>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/variants/$variantId"
        return try {
            val uid = requireUserId()
            require(variantId.isNotBlank()) { "Variant ID cannot be blank" }
            val cleanIndices = pageIndices
                .filter { it >= 0 }
                .distinct()
                .sorted()
                .take(CvFieldLimits.ATTACHED_PAGES_MAX)
                .map { it.toLong() }
            val docRef = db.collection("users").document(uid).collection("variants").document(variantId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "attachedPageIndices" to cleanIndices,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVariantStatus(variantId: String, status: VariantStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/variants/$variantId"
        return try {
            val uid = requireUserId()
            require(variantId.isNotBlank()) { "Variant ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("variants").document(variantId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVariant(variantId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/variants/$variantId"
        return try {
            val uid = requireUserId()
            require(variantId.isNotBlank()) { "Variant ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("variants").document(variantId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeApplications(): Flow<List<JobApplication>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/applications"
        emitAll(
            db.collection("users").document(uid).collection("applications")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JobApplication::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun createApplication(
        variantId: String,
        jobTitle: String,
        companyName: String,
        channel: ApplicationChannel,
        stage: ApplicationStage = ApplicationStage.SENT,
        recipientEmail: String = "",
        recipientPhone: String = "",
        subject: String = "",
        coverMessage: String = "",
        atsMatchScore: Int = 0,
        appliedAtMs: Long = System.currentTimeMillis(),
        followUpDueMs: Long = 0L,
        nextAction: String = "",
        notes: String = "",
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications"
        return try {
            val uid = requireUserId()
            val cleanJobTitle = jobTitle.trim().take(CvFieldLimits.JOB_TITLE_MAX)
            require(cleanJobTitle.isNotEmpty()) { "Job title is required" }

            val docRef = db.collection("users").document(uid).collection("applications").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "variantId" to variantId.trim().take(128),
                "jobTitle" to cleanJobTitle,
                "companyName" to companyName.trim().take(CvFieldLimits.COMPANY_MAX),
                "channel" to channel.name,
                "stage" to stage.name,
                "recipientEmail" to recipientEmail.trim().take(CvFieldLimits.EMAIL_MAX),
                "recipientPhone" to recipientPhone.trim().take(CvFieldLimits.PHONE_MAX),
                "subject" to subject.trim().take(CvFieldLimits.SUBJECT_MAX),
                "coverMessage" to coverMessage.trim().take(CvFieldLimits.COVER_MSG_MAX),
                "atsMatchScore" to atsMatchScore.coerceIn(0, 100).toLong(),
                "appliedAtMs" to appliedAtMs.coerceAtLeast(0L),
                "followUpDueMs" to followUpDueMs.coerceAtLeast(0L),
                "followUpCount" to 0L,
                "nextAction" to nextAction.trim().take(CvFieldLimits.NEXT_ACTION_MAX),
                "notes" to notes.trim().take(CvFieldLimits.APP_NOTES_MAX),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateApplicationStage(appId: String, stage: ApplicationStage): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications/$appId"
        return try {
            val uid = requireUserId()
            require(appId.isNotBlank()) { "Application ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("applications").document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "stage" to stage.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateApplicationDetails(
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
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications/$appId"
        return try {
            val uid = requireUserId()
            require(appId.isNotBlank()) { "Application ID cannot be blank" }
            val cleanJobTitle = jobTitle.trim().take(CvFieldLimits.JOB_TITLE_MAX)
            require(cleanJobTitle.isNotEmpty()) { "Job title cannot be empty" }
            val docRef = db.collection("users").document(uid).collection("applications").document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "jobTitle" to cleanJobTitle,
                    "companyName" to companyName.trim().take(CvFieldLimits.COMPANY_MAX),
                    "channel" to channel.name,
                    "stage" to stage.name,
                    "recipientEmail" to recipientEmail.trim().take(CvFieldLimits.EMAIL_MAX),
                    "recipientPhone" to recipientPhone.trim().take(CvFieldLimits.PHONE_MAX),
                    "nextAction" to nextAction.trim().take(CvFieldLimits.NEXT_ACTION_MAX),
                    "notes" to notes.trim().take(CvFieldLimits.APP_NOTES_MAX),
                    "followUpDueMs" to followUpDueMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordApplicationFollowUp(
        appId: String,
        newFollowUpCount: Long,
        nextFollowUpDueMs: Long,
        nextAction: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications/$appId"
        return try {
            val uid = requireUserId()
            require(appId.isNotBlank()) { "Application ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("applications").document(appId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "followUpCount" to newFollowUpCount.coerceIn(0L, 50L),
                    "followUpDueMs" to nextFollowUpDueMs.coerceAtLeast(0L),
                    "nextAction" to nextAction.trim().take(CvFieldLimits.NEXT_ACTION_MAX),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteApplication(appId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/applications/$appId"
        return try {
            val uid = requireUserId()
            require(appId.isNotBlank()) { "Application ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("applications").document(appId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
