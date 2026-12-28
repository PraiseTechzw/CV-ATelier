package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ExtraCertificateFile(
    val file: File,
    val displayName: String,
    val sizeBytes: Long,
)

/**
 * Manages extra certificate / license / transcript PDFs (or scanned images converted to PDF)
 * attached offline to a specific CV variant or Base CV so they merge automatically into
 * exported PDFs, Print jobs, Gmail attachments, and WhatsApp shares.
 */
class CertificateAttachmentsStore(private val context: Context) {

    private fun safeKey(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "default" }

    private fun dirForVariant(variantId: String): File =
        File(File(context.filesDir, "certificates"), safeKey(variantId)).apply { mkdirs() }

    fun listAttachments(variantId: String): List<ExtraCertificateFile> {
        if (variantId.isBlank()) return emptyList()
        val dir = dirForVariant(variantId)
        val files = dir.listFiles { f -> f.isFile && f.extension.equals("pdf", ignoreCase = true) }
            ?: return emptyList()
        return files.sortedBy { it.lastModified() }.map { f ->
            ExtraCertificateFile(
                file = f,
                displayName = f.name.substringAfter("__", f.name),
                sizeBytes = f.length(),
            )
        }
    }

    fun deleteAttachment(file: File): Boolean {
        val baseDir = File(context.filesDir, "certificates").canonicalPath
        val targetPath = runCatching { file.canonicalPath }.getOrNull() ?: return false
        if (!targetPath.startsWith(baseDir)) return false
        return runCatching { file.delete() }.getOrDefault(false)
    }

    suspend fun importCertificateUri(variantId: String, uri: Uri): Result<ExtraCertificateFile> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                var displayName = "certificate.pdf"
                var reportedSize = -1L
                val mimeType = resolver.getType(uri).orEmpty().lowercase()

                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) {
                                displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                            }
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                reportedSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }

                if (reportedSize > MAX_CERT_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Certificate file exceeds 12 MB limit."),
                    )
                }

                val rawBytes = resolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_CERT_BYTES) {
                            throw IllegalArgumentException("Certificate file exceeds 12 MB limit.")
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected certificate file."))

                val cleanLabel = displayName
                    .replace(Regex("[^a-zA-Z0-9._ -]+"), "_")
                    .trim()
                    .take(64)
                    .ifBlank { "certificate.pdf" }
                val finalLabel = if (cleanLabel.endsWith(".pdf", ignoreCase = true)) cleanLabel else "$cleanLabel.pdf"
                val destDir = dirForVariant(variantId)
                val destFile = File(destDir, "${UUID.randomUUID().toString().take(8)}__$finalLabel")

                val isPdfHeader = rawBytes.size >= 5 &&
                    rawBytes.sliceArray(0..4).toString(Charsets.US_ASCII).startsWith("%PDF-")

                if (isPdfHeader) {
                    destFile.writeBytes(rawBytes)
                } else if (mimeType.startsWith("image/") || cleanLabel.lowercase().let {
                        it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
                    }
                ) {
                    val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                        ?: return@withContext Result.failure(IllegalArgumentException("Could not decode certificate image."))
                    val pdfDoc = PdfDocument()
                    val pageW = 595
                    val pageH = 842
                    val page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    val pad = 28f
                    val availW = pageW - pad * 2f
                    val availH = pageH - pad * 2f
                    val scale = minOf(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val left = (pageW - drawW) / 2f
                    val top = (pageH - drawH) / 2f
                    canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), null)
                    pdfDoc.finishPage(page)
                    bmp.recycle()
                    FileOutputStream(destFile).use { pdfDoc.writeTo(it) }
                    pdfDoc.close()
                } else {
                    return@withContext Result.failure(
                        IllegalArgumentException("Select a valid PDF, JPG, or PNG certificate file."),
                    )
                }

                Result.success(
                    ExtraCertificateFile(
                        file = destFile,
                        displayName = finalLabel,
                        sizeBytes = destFile.length(),
                    ),
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    companion object {
        const val MAX_CERT_BYTES = 12 * 1024 * 1024
    }
}
