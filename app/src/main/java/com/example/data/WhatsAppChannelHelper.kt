package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private val Context.whatsappChannelsDataStore by preferencesDataStore(name = "whatsapp_channels_store")

data class SavedWhatsAppChannel(
    val id: String,
    val name: String,
    val inviteUrl: String,
    val category: String = "Jobs",
    val notes: String = "",
    val addedAtMs: Long = System.currentTimeMillis(),
)

data class ParsedJobPost(
    val jobTitle: String,
    val companyName: String,
    val cleanedDescription: String,
    val detectedChannelUrl: String? = null,
    val isPureChannelLink: Boolean = false,
    val applicationContact: String? = null,
)

/**
 * Persists user-followed WhatsApp job channel links offline using DataStore.
 */
class WhatsAppChannelsStore(private val context: Context) {

    private val channelsKey = stringPreferencesKey("saved_channels_json")

    val channelsFlow: Flow<List<SavedWhatsAppChannel>> = context.whatsappChannelsDataStore.data.map { prefs ->
        decodeChannels(prefs[channelsKey].orEmpty())
    }

    suspend fun addChannel(name: String, rawUrl: String, category: String = "Jobs", notes: String = ""): Result<SavedWhatsAppChannel> {
        val normalizedUrl = WhatsAppChannelHelper.normalizeChannelUrl(rawUrl)
            ?: return Result.failure(
                IllegalArgumentException("Enter a valid WhatsApp Channel link (e.g. https://whatsapp.com/channel/…)."),
            )
        val cleanName = name.trim().ifBlank { "WhatsApp Job Channel" }.take(60)
        val cleanCategory = category.trim().ifBlank { "Jobs" }.take(24)
        val newItem = SavedWhatsAppChannel(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            inviteUrl = normalizedUrl,
            category = cleanCategory,
            notes = notes.trim().take(160),
        )
        context.whatsappChannelsDataStore.edit { prefs ->
            val current = decodeChannels(prefs[channelsKey].orEmpty()).toMutableList()
            val duplicateIdx = current.indexOfFirst { it.inviteUrl.equals(normalizedUrl, ignoreCase = true) }
            if (duplicateIdx >= 0) {
                current[duplicateIdx] = newItem.copy(id = current[duplicateIdx].id)
            } else {
                current.add(0, newItem)
            }
            prefs[channelsKey] = encodeChannels(current)
        }
        return Result.success(newItem)
    }

    suspend fun removeChannel(channelId: String) {
        context.whatsappChannelsDataStore.edit { prefs ->
            val updated = decodeChannels(prefs[channelsKey].orEmpty()).filterNot { it.id == channelId }
            prefs[channelsKey] = encodeChannels(updated)
        }
    }

    private fun encodeChannels(list: List<SavedWhatsAppChannel>): String {
        val arr = JSONArray()
        list.forEach { ch ->
            arr.put(
                JSONObject().apply {
                    put("id", ch.id)
                    put("name", ch.name)
                    put("url", ch.inviteUrl)
                    put("category", ch.category)
                    put("notes", ch.notes)
                    put("addedAt", ch.addedAtMs)
                },
            )
        }
        return arr.toString()
    }

    private fun decodeChannels(raw: String): List<SavedWhatsAppChannel> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "").trim()
                    if (url.isBlank()) continue
                    add(
                        SavedWhatsAppChannel(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "WhatsApp Channel"),
                            inviteUrl = url,
                            category = obj.optString("category", "Jobs"),
                            notes = obj.optString("notes", ""),
                            addedAtMs = obj.optLong("addedAt", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Official, Play-Policy-compliant WhatsApp Channels helper:
 * - Normalizes & opens https://whatsapp.com/channel/... deep links in WhatsApp / WhatsApp Business
 * - Smart-parses forwarded/pasted WhatsApp job posts (strips bold/italic markdown noise, extracts Role & Company)
 * - Hands off tailored CV PDF + recruiter message directly to WhatsApp (with system share fallback)
 */
object WhatsAppChannelHelper {

    private const val PKG_WHATSAPP = "com.whatsapp"
    private const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    private val channelUrlRegex = Regex(
        """https?://(?:www\.)?whatsapp\.com/channel/[A-Za-z0-9_\-]+""",
        RegexOption.IGNORE_CASE,
    )

    private val rolePatterns = listOf(
        Regex("""(?i)(?:position|role|job\s*title|vacancy|hiring\s*for|title)\s*[:\-–—]\s*(.+)"""),
        Regex("""(?i)^we(?:'re|\s+are)\s+hiring\s+(?:a|an)?\s*(.+?)(?:!|\.|\||at\b|in\b|$)"""),
    )
    private val companyPatterns = listOf(
        Regex("""(?i)(?:company|employer|organization|organisation|client|hiring\s*team)\s*[:\-–—]\s*(.+)"""),
    )
    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val phoneRegex = Regex("""(?:\+?\d[\d\s\-()]{7,18}\d)""")

    fun normalizeChannelUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val matched = channelUrlRegex.find(trimmed)?.value
        if (matched != null) {
            return matched
                .replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
                .replaceFirst(Regex("^https://www\\.", RegexOption.IGNORE_CASE), "https://")
        }
        val bareChannel = Regex("""^(?:www\.)?whatsapp\.com/channel/([A-Za-z0-9_\-]+)""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        return bareChannel?.groupValues?.getOrNull(1)?.let { "https://whatsapp.com/channel/$it" }
    }

    fun extractFirstChannelUrl(text: String): String? =
        channelUrlRegex.find(text)?.value
            ?.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
            ?.replaceFirst(Regex("^https://www\\.", RegexOption.IGNORE_CASE), "https://")

    fun parseWhatsAppJobPost(rawText: String): ParsedJobPost {
        val trimmed = rawText.trim()
        val channelUrl = extractFirstChannelUrl(trimmed)

        // Check if shared text is essentially just a channel invite link
        val withoutUrl = channelUrl?.let { trimmed.replace(it, "").trim() } ?: trimmed
        val isPureLink = channelUrl != null && withoutUrl.length < 36

        // Unwrap paired WhatsApp formatting markers (*bold*, _italic_, ~strike~, ```mono```) FIRST,
        // then strip leading bullet/emoji prefixes so *Role:* cleanly becomes Role:.
        val cleanedLines = trimmed.lines().map { line ->
            line.replace("```", "")
                .replace(Regex("""\*([^*\n]+)\*"""), "$1")
                .replace(Regex("""_([^_\n]+)_"""), "$1")
                .replace(Regex("""~([^~\n]+)~"""), "$1")
                .replace(Regex("""^\s*[*•▪▸➤🔥💼📢🚨✅⭐]+\s*"""), "")
                .trim()
        }.filter { it.isNotBlank() }

        val cleanedText = cleanedLines.joinToString("\n")

        var detectedRole = ""
        for (line in cleanedLines) {
            for (pattern in rolePatterns) {
                val m = pattern.find(line)
                val value = m?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', '!', ':', '-')
                if (!value.isNullOrBlank() && value.length in 2..80) {
                    detectedRole = value
                    break
                }
            }
            if (detectedRole.isNotBlank()) break
        }
        if (detectedRole.isBlank()) {
            val fallback = cleanedLines.firstOrNull { line ->
                line.length in 4..64 && !line.contains("http", ignoreCase = true) && !line.contains("follow", ignoreCase = true)
            }
            if (fallback != null) {
                detectedRole = fallback
                    .replace(Regex("""^(?:urgently\s+)?hiring\s*[:\-–—]?\s*""", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .take(72)
            }
        }

        var detectedCompany = ""
        for (line in cleanedLines) {
            for (pattern in companyPatterns) {
                val m = pattern.find(line)
                val value = m?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', '!', ':', '-')
                if (!value.isNullOrBlank() && value.length in 2..64) {
                    detectedCompany = value
                    break
                }
            }
            if (detectedCompany.isNotBlank()) break
        }
        if (detectedCompany.isBlank()) {
            // Try matching "Role at Company" on the first few lines
            for (line in cleanedLines.take(4)) {
                val atMatch = Regex("""\bat\s+([A-Z][A-Za-z0-9&.\- ]{1,36})""").find(line)
                val candidate = atMatch?.groupValues?.getOrNull(1)?.trim()
                if (!candidate.isNullOrBlank() && candidate.lowercase() !in setOf("least", "once", "all", "time")) {
                    detectedCompany = candidate
                    break
                }
            }
        }

        val email = emailRegex.find(cleanedText)?.value
        val contact = email ?: phoneRegex.find(cleanedText)?.value

        return ParsedJobPost(
            jobTitle = detectedRole,
            companyName = detectedCompany,
            cleanedDescription = cleanedText,
            detectedChannelUrl = channelUrl,
            isPureChannelLink = isPureLink,
            applicationContact = contact,
        )
    }

    fun installedWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        return listOf(PKG_WHATSAPP, PKG_WHATSAPP_BUSINESS).firstOrNull { pkg ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun openWhatsAppChannel(context: Context, inviteUrl: String): Result<Unit> {
        val normalized = normalizeChannelUrl(inviteUrl)
            ?: return Result.failure(IllegalArgumentException("Invalid WhatsApp Channel URL."))
        val uri = Uri.parse(normalized)
        val waPkg = installedWhatsAppPackage(context)
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (waPkg != null) setPackage(waPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            try {
                val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openWhatsAppApp(context: Context): Boolean {
        val waPkg = installedWhatsAppPackage(context) ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(waPkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    fun buildApplicationMessage(jobTitle: String, companyName: String): String {
        val companyPart = if (companyName.isNotBlank()) " at $companyName" else ""
        return "Hello! Please find my tailored CV attached for the $jobTitle role$companyPart. I would welcome the opportunity to discuss how my experience fits your team. Thank you!"
    }

    fun sharePdfViaWhatsApp(
        context: Context,
        file: File,
        jobTitle: String,
        companyName: String,
    ): Result<Boolean> {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val message = buildApplicationMessage(jobTitle, companyName)
            val waPkg = installedWhatsAppPackage(context)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, message)
                putExtra(Intent.EXTRA_SUBJECT, "$jobTitle CV")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (waPkg != null) setPackage(waPkg)
            }
            if (waPkg != null) {
                context.startActivity(intent)
                Result.success(true) // Opened directly in WhatsApp
            } else {
                val chooser = Intent.createChooser(intent, "Send CV PDF").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Result.success(false) // Fallback to system share sheet
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
