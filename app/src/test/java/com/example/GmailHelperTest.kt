package com.example

import com.example.data.CvVariant
import com.example.data.GmailHelper
import com.example.data.JobApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GmailHelperTest {

    @Test
    fun extractEmails_prioritizesHiringAddressesAndDeduplicates() {
        val jd = """
            Questions? Contact info@acme.com.
            Send your CV to careers@acme.com or HR@acme.com!
            Duplicate: CAREERS@acme.com.
        """.trimIndent()
        val extracted = GmailHelper.extractEmails(jd)
        assertEquals(listOf("careers@acme.com", "HR@acme.com", "info@acme.com"), extracted)
    }

    @Test
    fun isValidEmail_rejectsMalformedAndHeaderInjection() {
        assertTrue(GmailHelper.isValidEmail("recruiter@company.co.uk"))
        assertFalse(GmailHelper.isValidEmail("not-an-email"))
        assertFalse(GmailHelper.isValidEmail("a@b..com"))
        assertFalse(GmailHelper.isValidEmail("hr@company.com\nBcc: evil@x.com"))
    }

    @Test
    fun sanitizeHeaderLine_stripsLineBreaksAndTabs() {
        val raw = "Application:\r\nSenior Engineer\t—\nMonzo"
        assertEquals("Application: Senior Engineer — Monzo", GmailHelper.sanitizeHeaderLine(raw))
    }

    @Test
    fun buildSubjectAndCoverEmail_includeRealDetails() {
        val variant = CvVariant(
            jobTitle = "Android Engineer",
            companyName = "Monzo",
            contactHeader = "Jane Doe\njane@example.com\nLondon, UK",
            tailoredSummary = "Built resilient Kotlin & Compose mobile apps.",
            tailoredSkills = listOf("Kotlin", "Jetpack Compose", "Coroutines"),
        )
        val subject = GmailHelper.buildSubject(variant.jobTitle, variant.companyName, "Jane Doe")
        assertTrue(subject.contains("Android Engineer"))
        assertTrue(subject.contains("Monzo"))
        assertTrue(subject.contains("Jane Doe"))

        val body = GmailHelper.buildCoverEmail(variant)
        assertTrue(body.contains("Dear Monzo Hiring Team"))
        assertTrue(body.contains("Kotlin, Jetpack Compose, Coroutines"))
        assertTrue(body.contains("Jane Doe"))
    }

    @Test
    fun followUpAndThankYouTemplates_referenceRoleAndCompany() {
        val app = JobApplication(
            jobTitle = "Product Designer",
            companyName = "Stripe",
            appliedAtMs = 1_735_000_000_000L,
        )
        val followUp = GmailHelper.buildFollowUpEmail(app, "Jane Doe")
        assertTrue(followUp.subject.contains("Product Designer"))
        assertTrue(followUp.body.contains("Stripe"))

        val thankYou = GmailHelper.buildThankYouEmail(app, "Jane Doe")
        assertTrue(thankYou.subject.contains("Thank you"))
        assertTrue(thankYou.body.contains("Jane Doe"))
    }

    @Test
    fun formatRelativeDate_handlesPastAndFuture() {
        val now = 1_735_000_000_000L
        assertEquals("Just now", GmailHelper.formatRelativeDate(now - 10_000L, now))
        assertEquals("Yesterday", GmailHelper.formatRelativeDate(now - GmailHelper.DAY_MS - 1_000L, now))
        assertEquals("3d ago", GmailHelper.formatRelativeDate(now - 3 * GmailHelper.DAY_MS - 1_000L, now))
        assertEquals("Due today", GmailHelper.formatRelativeDate(now + 3_600_000L, now))
    }
}
