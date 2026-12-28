package com.example

import com.example.data.AgentApplicationPacket
import com.example.data.CvVariant
import com.example.data.TailoredCvDraft
import com.example.ui.recalculateAtsAlignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FullFidelityCvAndAgentTest {

    @Test
    fun atsAlignment_includesCertificationsLanguagesAwardsAndReferences() {
        val variant = CvVariant(
            id = "v1",
            matchedKeywords = listOf("Kotlin"),
            missingKeywords = listOf("AWS Solutions Architect", "Swahili", "Dean's List", "Dr. Ochieng"),
            atsMatchScore = 20L,
        )

        val result = recalculateAtsAlignment(
            variant = variant,
            headline = "Senior Kotlin Engineer",
            summary = "Builds reliable Android apps.",
            skills = listOf("Kotlin"),
            roles = emptyList(),
            education = "BSc Computer Science",
            projects = "",
            certifications = "AWS Solutions Architect Associate (2025)",
            languages = "English (Fluent), Swahili (Native)",
            awards = "Dean's List 2022",
            references = "Dr. Ochieng — University of Nairobi",
        )

        assertEquals(100, result.score)
        assertTrue(result.missing.isEmpty())
        assertEquals(5, result.matched.size)
    }

    @Test
    fun legacyVariant_defaultsNewFieldsSafely() {
        val legacy = CvVariant(id = "legacy-1", jobTitle = "Engineer")
        assertEquals("", legacy.tailoredCertifications)
        assertEquals("", legacy.tailoredLanguages)
        assertEquals("", legacy.tailoredAwards)
        assertEquals("", legacy.tailoredReferences)
        assertTrue(legacy.attachedPageIndices.isEmpty())
    }

    @Test
    fun agentPacket_retainsCertificatePagesAndSections() {
        val draft = TailoredCvDraft(
            tailoredHeadline = "Nurse Practitioner",
            tailoredSummary = "Summary",
            tailoredSkills = listOf("Triage"),
            experienceRoles = emptyList(),
            tailoredEducation = "BSN",
            tailoredProjects = "",
            tailoredCertifications = "RN License #99412",
            certificatePageIndices = listOf(1, 2),
            atsMatchScore = 88,
            matchedKeywords = listOf("Triage"),
            missingKeywords = emptyList(),
            tailorNotes = "Kept license pages.",
        )
        val variant = CvVariant(
            id = "v-cert",
            jobTitle = "Nurse Practitioner",
            tailoredCertifications = draft.tailoredCertifications,
            attachedPageIndices = draft.certificatePageIndices.map { it.toLong() },
            atsMatchScore = draft.atsMatchScore.toLong(),
        )
        val packet = AgentApplicationPacket(
            variant = variant,
            suggestedRecipientEmail = "hr@hospital.org",
            emailSubject = "Application: Nurse Practitioner",
            emailBody = "Please find my CV and certificates attached.",
            whatsappMessage = "Hi, applying for Nurse Practitioner.",
            interviewQuestions = listOf("Tell us about a high-acuity triage case."),
            actionChecklist = listOf("Confirm RN License PDF page is attached."),
        )

        assertEquals(listOf(1L, 2L), packet.variant.attachedPageIndices)
        assertEquals("RN License #99412", packet.variant.tailoredCertifications)
        assertEquals("hr@hospital.org", packet.suggestedRecipientEmail)
    }
}
