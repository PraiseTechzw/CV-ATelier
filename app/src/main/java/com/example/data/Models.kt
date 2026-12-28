package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TailorTone(val label: String, val guidance: String) {
    EXECUTIVE("Executive", "Strategic, leadership-focused, outcome-driven phrasing."),
    TECHNICAL("Technical", "Precise engineering terminology, stack keywords, architecture & metrics."),
    CONCISE("Concise", "Crisp high-impact bullets ideal for 1-page recruiter scans."),
    CREATIVE("Creative", "Distinctive voice highlighting craft, storytelling, and innovation.");

    companion object {
        fun safeFrom(raw: String?): TailorTone =
            entries.firstOrNull { it.name == raw } ?: EXECUTIVE
    }
}

enum class VariantStatus(val label: String) {
    DRAFT("Draft"),
    READY("Ready"),
    APPLIED("Applied");

    companion object {
        fun safeFrom(raw: String?): VariantStatus =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

@Keep
@IgnoreExtraProperties
data class BaseCv(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val pageCount: Long = 1L,
    val localPdfPath: String = "",
    val contactHeader: String = "",
    val extractedSummary: String = "",
    val extractedText: String = "",
    val detectedSkills: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CvVariant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val baseCvId: String = "",
    val baseCvTitle: String = "",
    val jobTitle: String = "",
    val companyName: String = "",
    val jobDescription: String = "",
    val contactHeader: String = "",
    val tailoredHeadline: String = "",
    val tailoredSummary: String = "",
    val tailoredSkills: List<String> = emptyList(),
    /**
     * Each entry is encoded as "ROLE||COMPANY||DATES||bullet1\nbullet2"
     * so Firestore rules can validate it as a bounded string array without nested map rules.
     */
    val tailoredExperience: List<String> = emptyList(),
    val tailoredEducation: String = "",
    val tailoredProjects: String = "",
    val tailoredCertifications: String = "",
    val tailoredLanguages: String = "",
    val tailoredAwards: String = "",
    val tailoredReferences: String = "",
    /**
     * 0-based page indices from the source BaseCv PDF (e.g., scanned certificates, licenses,
     * transcripts, recommendation letters) to append directly onto exported variant PDFs.
     */
    val attachedPageIndices: List<Long> = emptyList(),
    val atsMatchScore: Long = 0L,
    val matchedKeywords: List<String> = emptyList(),
    val missingKeywords: List<String> = emptyList(),
    val tailorNotes: String = "",
    val tone: String = TailorTone.EXECUTIVE.name,
    val status: String = VariantStatus.READY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ExperienceRole(
    val role: String,
    val company: String,
    val period: String,
    val bullets: List<String>,
) {
    fun encode(): String {
        val cleanRole = role.replace("||", " ").trim().take(120)
        val cleanCompany = company.replace("||", " ").trim().take(120)
        val cleanPeriod = period.replace("||", " ").trim().take(80)
        val cleanBullets = bullets.map { it.trim().removePrefix("•").removePrefix("-").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
        return "$cleanRole||$cleanCompany||$cleanPeriod||$cleanBullets"
    }

    companion object {
        fun decode(raw: String): ExperienceRole {
            val parts = raw.split("||", limit = 4)
            return if (parts.size >= 4) {
                ExperienceRole(
                    role = parts[0].trim(),
                    company = parts[1].trim(),
                    period = parts[2].trim(),
                    bullets = parts[3].lines()
                        .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                        .filter { it.isNotEmpty() },
                )
            } else {
                ExperienceRole(
                    role = raw.lineSequence().firstOrNull()?.trim().orEmpty(),
                    company = "",
                    period = "",
                    bullets = raw.lines().drop(1)
                        .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                        .filter { it.isNotEmpty() },
                )
            }
        }
    }
}

data class ParsedCvPayload(
    val suggestedTitle: String,
    val contactHeader: String,
    val extractedSummary: String,
    val extractedText: String,
    val detectedSkills: List<String>,
)

data class ScannedJobImagePost(
    val jobTitle: String,
    val companyName: String,
    val jobDescription: String,
    val recruiterEmail: String = "",
    val applicationChannelHint: String = "",
)

/**
 * Ensures any recruiter email spotted on a job flyer/screenshot is embedded in the
 * job description text so downstream Gmail & AI Application Agent auto-detection finds it.
 */
internal fun mergeJobDescriptionWithContact(
    description: String,
    recruiterEmail: String,
): String {
    val cleanDesc = description.trim()
    val cleanEmail = recruiterEmail.trim()
    if (cleanEmail.isBlank() || cleanDesc.contains(cleanEmail, ignoreCase = true)) {
        return cleanDesc
    }
    return if (cleanDesc.isBlank()) {
        "Apply to: $cleanEmail"
    } else {
        "$cleanDesc\n\nApply to: $cleanEmail"
    }
}

data class TailoredCvDraft(
    val tailoredHeadline: String,
    val tailoredSummary: String,
    val tailoredSkills: List<String>,
    val experienceRoles: List<ExperienceRole>,
    val tailoredEducation: String,
    val tailoredProjects: String,
    val tailoredCertifications: String = "",
    val tailoredLanguages: String = "",
    val tailoredAwards: String = "",
    val tailoredReferences: String = "",
    val certificatePageIndices: List<Int> = emptyList(),
    val atsMatchScore: Int,
    val matchedKeywords: List<String>,
    val missingKeywords: List<String>,
    val tailorNotes: String,
)

data class AgentPrepResult(
    val interviewQuestions: List<String>,
    val actionChecklist: List<String>,
)

data class AgentApplicationPacket(
    val variant: CvVariant,
    val suggestedRecipientEmail: String,
    val emailSubject: String,
    val emailBody: String,
    val whatsappMessage: String,
    val interviewQuestions: List<String>,
    val actionChecklist: List<String>,
)

enum class ApplicationChannel(val label: String) {
    GMAIL("Gmail"),
    EMAIL("Email"),
    WHATSAPP("WhatsApp"),
    PORTAL("Portal");

    companion object {
        fun safeFrom(raw: String?): ApplicationChannel =
            entries.firstOrNull { it.name == raw } ?: GMAIL
    }
}

enum class ApplicationStage(val label: String, val isActive: Boolean) {
    SENT("Sent", true),
    SCREENING("Screening", true),
    INTERVIEW("Interview", true),
    OFFER("Offer", true),
    REJECTED("Rejected", false),
    WITHDRAWN("Withdrawn", false);

    companion object {
        fun safeFrom(raw: String?): ApplicationStage =
            entries.firstOrNull { it.name == raw } ?: SENT
    }
}

@Keep
@IgnoreExtraProperties
data class JobApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val variantId: String = "",
    val jobTitle: String = "",
    val companyName: String = "",
    val channel: String = ApplicationChannel.GMAIL.name,
    val stage: String = ApplicationStage.SENT.name,
    val recipientEmail: String = "",
    val recipientPhone: String = "",
    val subject: String = "",
    val coverMessage: String = "",
    val atsMatchScore: Long = 0L,
    val appliedAtMs: Long = 0L,
    val followUpDueMs: Long = 0L,
    val followUpCount: Long = 0L,
    val nextAction: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CoverEmailDraft(
    val subject: String,
    val body: String,
)

