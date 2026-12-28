package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Play-Policy-compliant Gmail & Email helper:
 * - Auto-extracts and prioritizes recruiter/HR email addresses from job descriptions
 * - Validates emails and sanitizes subject headers against newline injection
 * - Generates professional cover, follow-up, and post-interview thank-you templates
 * - Hands off tailored CV PDFs directly to Gmail (com.google.android.gm) with graceful fallback
 */
object GmailHelper {

    const val PKG_GMAIL = "com.google.android.gm"
    const val DAY_MS = 24L * 60L * 60L * 1000L

    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val validEmailStrictRegex = Regex("""^[A-Za-z0-9._%+\-]{1,64}@[A-Za-z0-9.\-]{1,189}\.[A-Za-z]{2,24}$""")
    private val priorityPrefixes = listOf(
        "careers@", "jobs@", "hr@", "recruiting@", "recruitment@",
        "talent@", "hiring@", "apply@", "applications@", "people@",
    )

    fun isValidEmail(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.length in 5..254 &&
            !trimmed.contains('\r') &&
            !trimmed.contains('\n') &&
            !trimmed.contains("..") &&
            validEmailStrictRegex.matches(trimmed)
    }

    fun sanitizeHeaderLine(raw: String, maxLen: Int = 180): String =
        raw.replace(Regex("[\\r\\n\\t]+"), " ").replace(Regex("\\s{2,}"), " ").trim().take(maxLen)

    /**
     * Extracts unique valid email addresses from a job post/description, placing hiring/HR
     * addresses first so applicants can tap once to fill the Gmail "To" field.
     */
    fun extractEmails(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val found = emailRegex.findAll(text)
            .map { it.value.trim().trimEnd('.', ',', ';', ':') }
            .filter { isValidEmail(it) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .toList()
        return found.sortedBy { addr ->
            val lower = addr.lowercase(Locale.ROOT)
            val idx = priorityPrefixes.indexOfFirst { lower.startsWith(it) }
            if (idx >= 0) idx else priorityPrefixes.size
        }
    }

    fun extractCandidateName(contactHeader: String): String {
        val firstLine = contactHeader.lines().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        return if (firstLine.contains("@") || firstLine.length > 60) "" else firstLine
    }

    fun buildSubject(jobTitle: String, companyName: String, candidateName: String = ""): String {
        val cleanRole = sanitizeHeaderLine(jobTitle, 80).ifBlank { "Open Position" }
        val cleanCompany = sanitizeHeaderLine(companyName, 50)
        val cleanName = sanitizeHeaderLine(candidateName, 50)
        return buildString {
            append("Application: ").append(cleanRole)
            if (cleanCompany.isNotBlank()) append(" — ").append(cleanCompany)
            if (cleanName.isNotBlank()) append(" | ").append(cleanName)
        }.take(180)
    }

    fun buildCoverEmail(variant: CvVariant): String {
        val candidateName = extractCandidateName(variant.contactHeader)
        val greeting = if (variant.companyName.isNotBlank()) {
            "Dear ${variant.companyName.trim()} Hiring Team,"
        } else {
            "Dear Hiring Team,"
        }
        val skillsLine = variant.tailoredSkills.take(4).joinToString(", ")
        val rolePart = variant.jobTitle.trim().ifBlank { "this role" }
        val companyPart = if (variant.companyName.isNotBlank()) " at ${variant.companyName.trim()}" else ""
        val skillsSentence = if (skillsLine.isNotBlank()) {
            " My background aligns closely with your needs across $skillsLine."
        } else ""
        val signOffName = candidateName.ifBlank { "Best regards" }
        val signOff = if (candidateName.isNotBlank()) {
            "Best regards,\n$candidateName"
        } else {
            "Kind regards,"
        }
        val contactTail = variant.contactHeader.lines()
            .drop(1)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(3)
            .joinToString(" • ")

        return buildString {
            append(greeting).append("\n\n")
            append("I am excited to submit my application for the $rolePart position$companyPart.")
            append(skillsSentence).append("\n\n")
            val summary = variant.tailoredSummary.trim()
            if (summary.isNotEmpty()) {
                append(summary.take(520)).append("\n\n")
            }
            append("Please find my tailored CV attached for your review. I would welcome the opportunity to discuss how I can contribute to your team.\n\n")
            append(signOff)
            if (contactTail.isNotBlank() && signOffName.isNotBlank()) {
                append("\n").append(contactTail)
            }
        }.trim()
    }

    fun buildFollowUpEmail(app: JobApplication, candidateName: String = ""): CoverEmailDraft {
        val role = sanitizeHeaderLine(app.jobTitle, 80).ifBlank { "the role" }
        val companyPart = if (app.companyName.isNotBlank()) " at ${app.companyName.trim()}" else ""
        val dateStr = if (app.appliedAtMs > 0L) {
            SimpleDateFormat("MMM d", Locale.US).format(Date(app.appliedAtMs))
        } else {
            "recently"
        }
        val subject = sanitizeHeaderLine("Following up: $role Application$companyPart", 180)
        val signOff = if (candidateName.isNotBlank()) "Best regards,\n$candidateName" else "Best regards,"
        val body = """
            Hello Hiring Team,

            I hope your week is going well. I wanted to briefly follow up on my application for the $role position$companyPart submitted on $dateStr.

            I remain very enthusiastic about the opportunity and would be happy to share any additional details or discuss how my experience fits your team's goals.

            Thank you for your time and consideration!

            $signOff
        """.trimIndent()
        return CoverEmailDraft(subject = subject, body = body)
    }

    fun buildThankYouEmail(app: JobApplication, candidateName: String = ""): CoverEmailDraft {
        val role = sanitizeHeaderLine(app.jobTitle, 80).ifBlank { "the role" }
        val companyPart = if (app.companyName.isNotBlank()) " at ${app.companyName.trim()}" else ""
        val subject = sanitizeHeaderLine("Thank you — $role Interview$companyPart", 180)
        val signOff = if (candidateName.isNotBlank()) "Warm regards,\n$candidateName" else "Warm regards,"
        val body = """
            Hello Hiring Team,

            Thank you so much for taking the time to speak with me about the $role position$companyPart. I truly enjoyed learning more about the team's priorities and how this role makes an impact.

            Our conversation reinforced my excitement about contributing to your goals. Please let me know if there is anything else I can share as you move forward with next steps.

            $signOff
        """.trimIndent()
        return CoverEmailDraft(subject = subject, body = body)
    }

    fun formatRelativeDate(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (epochMs <= 0L) return "Just now"
        val diff = nowMs - epochMs
        val absDays = kotlin.math.abs(diff) / DAY_MS
        return when {
            diff >= 0L && diff < 60L * 60L * 1000L -> "Just now"
            diff >= 0L && diff < DAY_MS -> {
                val hrs = (diff / (60L * 60L * 1000L)).coerceAtLeast(1L)
                "${hrs}h ago"
            }
            diff >= 0L && absDays == 1L -> "Yesterday"
            diff >= 0L && absDays < 30L -> "${absDays}d ago"
            diff >= 0L -> SimpleDateFormat("MMM d", Locale.US).format(Date(epochMs))
            absDays == 0L -> "Due today"
            absDays == 1L -> "Due tomorrow"
            else -> "In ${absDays}d"
        }
    }

    fun installedGmailPackage(context: Context): String? {
        val pm = context.packageManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(PKG_GMAIL, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(PKG_GMAIL, 0)
            }
            PKG_GMAIL
        } catch (_: Exception) {
            null
        }
    }

    fun openGmailApp(context: Context): Boolean {
        val pkg = installedGmailPackage(context) ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    /**
     * Opens Gmail compose (or falls back to the system email chooser) with pre-filled To, CC,
     * Subject, Cover Email body, and an optional attached CV PDF via scoped FileProvider.
     * Returns Result.success(true) if launched directly inside Gmail, false for chooser fallback.
     */
    fun sendApplicationViaGmail(
        context: Context,
        pdfFile: File?,
        recipientEmail: String,
        subject: String,
        body: String,
        ccEmail: String = "",
    ): Result<Boolean> {
        val cleanTo = recipientEmail.trim()
        if (cleanTo.isNotEmpty() && !isValidEmail(cleanTo)) {
            return Result.failure(IllegalArgumentException("Please enter a valid recipient email address."))
        }
        val cleanCc = ccEmail.trim()
        if (cleanCc.isNotEmpty() && !isValidEmail(cleanCc)) {
            return Result.failure(IllegalArgumentException("Please enter a valid CC email address."))
        }
        val cleanSubject = sanitizeHeaderLine(subject, 200)
        val gmailPkg = installedGmailPackage(context)

        return try {
            val intent = if (pdfFile != null && pdfFile.exists()) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    pdfFile,
                )
                Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:")
                }
            }.apply {
                if (cleanTo.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanTo))
                if (cleanCc.isNotEmpty()) putExtra(Intent.EXTRA_CC, arrayOf(cleanCc))
                putExtra(Intent.EXTRA_SUBJECT, cleanSubject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (gmailPkg != null) setPackage(gmailPkg)
            }

            if (gmailPkg != null) {
                try {
                    context.startActivity(intent)
                    Result.success(true)
                } catch (_: ActivityNotFoundException) {
                    intent.setPackage(null)
                    val chooser = Intent.createChooser(intent, "Send CV via Email").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                    Result.success(false)
                }
            } else {
                val chooser = Intent.createChooser(intent, "Send CV via Email").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Result.success(false)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Opens Gmail / email composer for lightweight follow-up or thank-you messages without attachments.
     */
    fun sendPlainEmailViaGmail(
        context: Context,
        recipientEmail: String,
        subject: String,
        body: String,
    ): Result<Boolean> = sendApplicationViaGmail(
        context = context,
        pdfFile = null,
        recipientEmail = recipientEmail,
        subject = subject,
        body = body,
    )
}
