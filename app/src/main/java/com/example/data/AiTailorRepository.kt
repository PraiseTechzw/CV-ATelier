package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiTailorRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiTailorRepository {

    private val parsedCvSchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string("Short descriptive label for this CV, e.g. 'Product Manager Master CV'"),
            "contactHeader" to Schema.string("First line: candidate full name. Subsequent lines: email, phone, location, LinkedIn/portfolio."),
            "extractedSummary" to Schema.string("Concise 2-4 sentence professional summary from the CV."),
            "extractedText" to Schema.string("Complete structured plain-text extraction of the CV preserving roles, companies, dates, achievements, education, and projects."),
            "detectedSkills" to Schema.array(
                items = Schema.string(),
                description = "Up to 25 distinct technical and professional skills found in the CV.",
            ),
        ),
    )

    private val experienceRoleSchema = Schema.obj(
        properties = mapOf(
            "role" to Schema.string("Job title or role"),
            "company" to Schema.string("Employer or organization name"),
            "period" to Schema.string("Employment dates, e.g. '2022 – Present'"),
            "bullets" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 strong, truthful achievement bullets tailored to the target job.",
            ),
        ),
    )

    private val tailoredCvSchema = Schema.obj(
        properties = mapOf(
            "tailoredHeadline" to Schema.string("Sharp 1-line headline aligned with the target role."),
            "tailoredSummary" to Schema.string("Compelling 3-4 sentence tailored professional summary matching the job description."),
            "tailoredSkills" to Schema.array(
                items = Schema.string(),
                description = "Up to 22 prioritized skills from the candidate's real background relevant to the job.",
            ),
            "experienceRoles" to Schema.array(
                items = experienceRoleSchema,
                description = "Tailored experience entries ordered by relevance and recency, strictly truthful to the original CV.",
            ),
            "tailoredEducation" to Schema.string("Complete education, institutions, degrees, dates, and honors."),
            "tailoredProjects" to Schema.string("Most relevant projects or achievements formatted cleanly."),
            "tailoredCertifications" to Schema.string("ALL certifications, licenses, diplomas, registrations, and trainings found in the source CV or attached certificate pages. Preserve every one verbatim with issuer and date if present."),
            "tailoredLanguages" to Schema.string("Languages and proficiency levels listed in the source CV (e.g. 'English (Fluent), Shona (Native)'). Empty string if none."),
            "tailoredAwards" to Schema.string("Awards, honors, scholarships, publications, or volunteer leadership listed in the source CV. Empty string if none."),
            "tailoredReferences" to Schema.string("Referees/references listed in the source CV (names, titles, contacts, or 'Available upon request'). Empty string if none."),
            "certificatePageNumbers" to Schema.array(
                items = Schema.integer(),
                description = "1-based page numbers from the attached source PDF that contain scanned certificates, diplomas, transcripts, licenses, IDs, or reference letters rather than main resume text pages.",
            ),
            "atsMatchScore" to Schema.integer("Realistic ATS match score between 0 and 100."),
            "matchedKeywords" to Schema.array(
                items = Schema.string(),
                description = "Up to 18 important keywords from the job description strongly reflected in the tailored CV.",
            ),
            "missingKeywords" to Schema.array(
                items = Schema.string(),
                description = "Up to 12 job description keywords or qualifications absent from the candidate's source CV.",
            ),
            "tailorNotes" to Schema.string("Actionable recruiter guidance explaining what was emphasized and any gaps to prepare for in interviews."),
        ),
    )

    private fun parseConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = parsedCvSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun tailorConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = tailoredCvSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val coverEmailSchema = Schema.obj(
        properties = mapOf(
            "subject" to Schema.string("Concise professional email subject line (under 90 chars)."),
            "body" to Schema.string("Warm, crisp, strictly truthful 130-190 word cover email ready to send in Gmail with CV attached."),
        ),
    )

    private fun emailConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = coverEmailSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val agentPrepSchema = Schema.obj(
        properties = mapOf(
            "interviewQuestions" to Schema.array(
                items = Schema.string(),
                description = "5 realistic interview questions for this role with concise talking-point tips grounded in the candidate's real background.",
            ),
            "actionChecklist" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concrete pre-application checklist items (e.g. confirm certificate pages, prepare example for a gap, verify recruiter contact).",
            ),
        ),
    )

    private fun prepConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = agentPrepSchema
        maxOutputTokens = 1536
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val jobPostSchema = Schema.obj(
        properties = mapOf(
            "jobTitle" to Schema.string("Exact job title / role advertised in the image. Empty string if not visible."),
            "companyName" to Schema.string("Employer or organization name visible in the image. Empty string if not specified."),
            "jobDescription" to Schema.string("Complete, clean plain-text transcription and structured summary of the job advert preserving ALL duties, requirements, qualifications, location/remote mode, salary, closing date, and how-to-apply instructions."),
            "recruiterEmail" to Schema.string("Recruiter or HR email address visible in the image. Empty string if none."),
            "applicationChannelHint" to Schema.string("Best matching application channel if shown: 'Gmail', 'WhatsApp', 'Portal', or empty string."),
        ),
    )

    private fun jobPostConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = jobPostSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryParseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = parseConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackParseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = parseConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryTailorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = tailorConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackTailorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = tailorConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryEmailModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = emailConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackEmailModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = emailConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryPrepModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = prepConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackPrepModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = prepConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryJobImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jobPostConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackJobImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jobPostConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        model: GenerativeModel,
        promptContent: Content,
        onProgressChars: ((Int) -> Unit)? = null,
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(promptContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onProgressChars?.invoke(buffer.length)
            }
        }
        return buffer.toString()
    }

    suspend fun parseUploadedCvPdf(
        pdfBytes: ByteArray,
        fileName: String,
    ): Result<ParsedCvPayload> = try {
        val promptContent = content {
            inlineData(pdfBytes, "application/pdf")
            text(
                """
                Read this uploaded CV/resume PDF accurately. Extract every real detail without inventing facts.
                Include ALL sections verbatim: contact info, summary, experience, education, CERTIFICATIONS & LICENSES (including any attached certificate/diploma/transcript pages), LANGUAGES, AWARDS/HONORS, VOLUNTEER/PUBLICATIONS, and REFEREES/REFERENCES.
                If the PDF contains scanned certificate, license, transcript, or recommendation pages, list their title, issuing body, and date clearly inside extractedText.
                Original file name: $fileName
                Return the structured JSON matching the schema. Keep extractedText thorough and well organized with section labels.
                """.trimIndent(),
            )
        }

        val jsonText = runWithFallback(primaryParseModel, fallbackParseModel) { model ->
            streamJson(model, promptContent)
        }
        if (jsonText.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty response while reading the PDF."))
        } else {
            val json = JSONObject(jsonText)
            Result.success(
                ParsedCvPayload(
                    suggestedTitle = json.optString("suggestedTitle").ifBlank {
                        fileName.removeSuffix(".pdf").replace('_', ' ').replace('-', ' ').trim()
                            .ifBlank { "My Resume" }
                    },
                    contactHeader = json.optString("contactHeader"),
                    extractedSummary = json.optString("extractedSummary"),
                    extractedText = json.optString("extractedText"),
                    detectedSkills = json.optJSONArray("detectedSkills").toStringList(25),
                ),
            )
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "PDF parsing timed out", e)
        Result.failure(IllegalStateException("PDF reading timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to parse CV PDF with Gemini", e)
        Result.failure(e)
    }

    suspend fun tailorCvForJob(
        baseCv: BaseCv,
        localPdfBytes: ByteArray?,
        jobTitle: String,
        companyName: String,
        jobDescription: String,
        tone: TailorTone,
        onProgressChars: ((Int) -> Unit)? = null,
    ): Result<TailoredCvDraft> = try {
        val promptContent = content {
            if (localPdfBytes != null && localPdfBytes.isNotEmpty() && localPdfBytes.size <= 14 * 1024 * 1024) {
                inlineData(localPdfBytes, "application/pdf")
            }
            text(
                """
                You are an expert executive resume writer and ATS strategist.
                Tailor the candidate's real CV specifically for the target job below.
                CRITICAL TRUTHFULNESS & PRESERVATION RULES:
                1. Do NOT fabricate employers, degrees, dates, certificates, or fake metrics.
                2. NEVER drop or remove CERTIFICATIONS, LICENSES, LANGUAGES, AWARDS, or REFEREES/REFERENCES that exist in the source CV or attached PDF pages. Copy them accurately into their dedicated JSON fields.
                3. If the attached PDF contains supporting pages (scanned certificates, diplomas, transcripts, professional licenses, recommendation letters), identify every 1-based page number of those supporting pages in `certificatePageNumbers` so the app preserves and appends the original certificate pages onto the exported PDF automatically.

                Tone style: ${tone.label} — ${tone.guidance}
                Target Job Title: $jobTitle
                Target Company: ${companyName.ifBlank { "Not specified" }}

                Job Description:
                $jobDescription

                Source CV Contact Header:
                ${baseCv.contactHeader}

                Source CV Extracted Text:
                ${baseCv.extractedText.ifBlank { baseCv.extractedSummary }}

                Return valid structured JSON adhering strictly to the schema.
                """.trimIndent(),
            )
        }

        val jsonText = runWithFallback(primaryTailorModel, fallbackTailorModel) { model ->
            streamJson(model, promptContent, onProgressChars)
        }

        if (jsonText.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty response while tailoring your CV."))
        } else {
            val json = JSONObject(jsonText)
            val rolesJson = json.optJSONArray("experienceRoles") ?: JSONArray()
            val roles = buildList {
                for (i in 0 until rolesJson.length()) {
                    val obj = rolesJson.optJSONObject(i) ?: continue
                    add(
                        ExperienceRole(
                            role = obj.optString("role"),
                            company = obj.optString("company"),
                            period = obj.optString("period"),
                            bullets = obj.optJSONArray("bullets").toStringList(8),
                        ),
                    )
                }
            }
            val certPagesArr = json.optJSONArray("certificatePageNumbers")
            val maxPages = baseCv.pageCount.toInt().coerceAtLeast(1)
            val zeroBasedCertPages = buildList {
                if (certPagesArr != null) {
                    for (i in 0 until minOf(certPagesArr.length(), 25)) {
                        val oneBased = certPagesArr.optInt(i, -1)
                        if (oneBased in 1..maxPages) {
                            add(oneBased - 1)
                        }
                    }
                }
            }.distinct().sorted()

            Result.success(
                TailoredCvDraft(
                    tailoredHeadline = json.optString("tailoredHeadline"),
                    tailoredSummary = json.optString("tailoredSummary"),
                    tailoredSkills = json.optJSONArray("tailoredSkills").toStringList(25),
                    experienceRoles = roles.take(12),
                    tailoredEducation = json.optString("tailoredEducation"),
                    tailoredProjects = json.optString("tailoredProjects"),
                    tailoredCertifications = json.optString("tailoredCertifications"),
                    tailoredLanguages = json.optString("tailoredLanguages"),
                    tailoredAwards = json.optString("tailoredAwards"),
                    tailoredReferences = json.optString("tailoredReferences"),
                    certificatePageIndices = zeroBasedCertPages,
                    atsMatchScore = json.optInt("atsMatchScore", 75).coerceIn(0, 100),
                    matchedKeywords = json.optJSONArray("matchedKeywords").toStringList(20),
                    missingKeywords = json.optJSONArray("missingKeywords").toStringList(20),
                    tailorNotes = json.optString("tailorNotes"),
                ),
            )
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "CV tailoring timed out", e)
        Result.failure(IllegalStateException("Tailoring timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to tailor CV with Gemini", e)
        Result.failure(e)
    }

    suspend fun generateCoverEmail(
        variant: CvVariant,
        recipientEmail: String = "",
    ): Result<CoverEmailDraft> = try {
        val candidateName = GmailHelper.extractCandidateName(variant.contactHeader)
        val promptContent = content {
            text(
                """
                Write a concise, high-response-rate job application email ready to send via Gmail with the candidate's tailored CV PDF attached.
                CRITICAL TRUTHFULNESS RULE: Do NOT invent employers, years of experience, certifications, or metrics. Use only facts present in the tailored CV below.
                Keep it human, confident, and brief (130-190 words). Include a clean sign-off using the candidate's real name if present.

                Candidate Name: ${candidateName.ifBlank { "Not specified" }}
                Target Role: ${variant.jobTitle}
                Company: ${variant.companyName.ifBlank { "Hiring Team" }}
                Recipient Email: ${recipientEmail.ifBlank { "Not specified" }}
                Tailored Headline: ${variant.tailoredHeadline}
                Summary: ${variant.tailoredSummary}
                Top Skills: ${variant.tailoredSkills.take(8).joinToString(", ")}
                Matched Keywords: ${variant.matchedKeywords.take(8).joinToString(", ")}
                Job Description Snippet: ${variant.jobDescription.take(1500)}

                Return JSON matching the schema with "subject" and "body".
                """.trimIndent(),
            )
        }
        val jsonText = runWithFallback(primaryEmailModel, fallbackEmailModel) { model ->
            streamJson(model, promptContent)
        }
        if (jsonText.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty cover email draft."))
        } else {
            val json = JSONObject(jsonText)
            val subject = GmailHelper.sanitizeHeaderLine(
                json.optString("subject").ifBlank {
                    GmailHelper.buildSubject(variant.jobTitle, variant.companyName, candidateName)
                },
                180,
            )
            val body = json.optString("body").trim().ifBlank {
                GmailHelper.buildCoverEmail(variant)
            }
            Result.success(CoverEmailDraft(subject = subject, body = body))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Cover email generation timed out", e)
        Result.failure(IllegalStateException("Cover email drafting timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to draft cover email with Gemini", e)
        Result.failure(e)
    }

    suspend fun generateAgentInterviewPrep(
        variant: CvVariant,
    ): Result<AgentPrepResult> = try {
        val promptContent = content {
            text(
                """
                You are an AI Career Application Agent preparing the candidate before they hit Send.
                Based strictly on the tailored CV and job description below, provide:
                1. Five realistic interview questions with brief answer tips grounded in the candidate's real background.
                2. Three to five crisp pre-apply action checklist items (such as double-checking certificate attachments, addressing any missing keyword honestly, and timing a follow-up).

                Target Role: ${variant.jobTitle}
                Company: ${variant.companyName.ifBlank { "Hiring Team" }}
                ATS Score: ${variant.atsMatchScore}%
                Certifications Attached: ${if (variant.attachedPageIndices.isNotEmpty()) "${variant.attachedPageIndices.size} PDF page(s)" else "None auto-detected"}
                Certifications Text: ${variant.tailoredCertifications.ifBlank { "None listed" }}
                Missing Keywords: ${variant.missingKeywords.joinToString(", ").ifBlank { "None" }}
                Summary: ${variant.tailoredSummary.take(600)}
                Job Description Snippet: ${variant.jobDescription.take(1400)}

                Return JSON matching the schema.
                """.trimIndent(),
            )
        }
        val jsonText = runWithFallback(primaryPrepModel, fallbackPrepModel) { model ->
            streamJson(model, promptContent)
        }
        val json = JSONObject(jsonText)
        Result.success(
            AgentPrepResult(
                interviewQuestions = json.optJSONArray("interviewQuestions").toStringList(6),
                actionChecklist = json.optJSONArray("actionChecklist").toStringList(6),
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to generate agent interview prep", e)
        Result.failure(e)
    }

    suspend fun parseJobPostImage(
        imageBytes: ByteArray,
        mimeType: String = "image/jpeg",
    ): Result<ScannedJobImagePost> = try {
        if (imageBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("The selected image is empty."))
        }
        val promptContent = content {
            inlineData(imageBytes, mimeType)
            text(
                """
                Read this job posting image, flyer, poster, or screenshot accurately.
                CRITICAL RULES:
                1. Transcribe and organize every real detail visible in the image WITHOUT inventing missing facts.
                2. Extract the exact `jobTitle` and `companyName`.
                3. In `jobDescription`, produce a clean, well-structured plain-text version containing: role overview, responsibilities, required qualifications/skills, location/work mode, salary/benefits (if shown), closing date/deadline (if shown), and application instructions (including phone/WhatsApp/email/portal links).
                4. Extract `recruiterEmail` accurately if any email address appears.
                5. Set `applicationChannelHint` to 'Gmail', 'WhatsApp', 'Portal', or '' based on how the advert says to apply.
                Return valid JSON matching the schema. If the image does not contain a job posting, still transcribe what is readable clearly and leave unknown fields empty.
                """.trimIndent(),
            )
        }
        val jsonText = runWithFallback(primaryJobImageModel, fallbackJobImageModel) { model ->
            streamJson(model, promptContent)
        }
        if (jsonText.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty response while reading the job image."))
        } else {
            val json = JSONObject(jsonText)
            val description = json.optString("jobDescription").trim()
            val email = json.optString("recruiterEmail").trim()
            val mergedDesc = mergeJobDescriptionWithContact(description, email)
            Result.success(
                ScannedJobImagePost(
                    jobTitle = json.optString("jobTitle").trim(),
                    companyName = json.optString("companyName").trim(),
                    jobDescription = mergedDesc,
                    recruiterEmail = email,
                    applicationChannelHint = json.optString("applicationChannelHint").trim(),
                ),
            )
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Job image parsing timed out", e)
        Result.failure(IllegalStateException("Reading the job image timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to parse job post image with Gemini", e)
        Result.failure(e)
    }

    private fun JSONArray?.toStringList(maxCount: Int): List<String> {
        if (this == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until minOf(length(), maxCount)) {
            val value = optString(i).trim()
            if (value.isNotEmpty()) result.add(value)
        }
        return result
    }
}
