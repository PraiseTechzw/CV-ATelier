package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

data class ImportedPdfInfo(
    val localPath: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val bytes: ByteArray,
)

class PdfStorageManager(private val context: Context) {

    private val cvsDir: File
        get() = File(context.filesDir, "cvs").apply { mkdirs() }

    private val variantsDir: File
        get() = File(context.filesDir, "variants").apply { mkdirs() }

    suspend fun importPdfFromUri(uri: Uri): Result<ImportedPdfInfo> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = "resume.pdf"
            var reportedSize = -1L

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

            if (reportedSize > MAX_PDF_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("PDF exceeds 16 MB limit. Please upload a smaller PDF."),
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
                    if (total > MAX_PDF_BYTES) {
                        throw IllegalArgumentException("PDF exceeds 16 MB limit. Please upload a smaller PDF.")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected PDF."))

            // Validate PDF magic header (%PDF-)
            if (rawBytes.size < 5 || !rawBytes.sliceArray(0..4).toString(Charsets.US_ASCII).startsWith("%PDF-")) {
                return@withContext Result.failure(
                    IllegalArgumentException("The selected file is not a valid PDF document."),
                )
            }

            val safeName = displayName.ifBlank { "resume.pdf" }
            val destFile = File(cvsDir, "${UUID.randomUUID()}.pdf")
            destFile.writeBytes(rawBytes)

            val pageCount = readPageCount(destFile)
            Result.success(
                ImportedPdfInfo(
                    localPath = destFile.absolutePath,
                    fileName = safeName,
                    fileSizeBytes = rawBytes.size.toLong(),
                    pageCount = pageCount.coerceAtLeast(1),
                    bytes = rawBytes,
                ),
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun readBytesIfExists(localPath: String): ByteArray? {
        if (localPath.isBlank()) return null
        val file = File(localPath)
        return if (file.exists() && file.canRead() && file.length() in 1..MAX_PDF_BYTES) {
            runCatching { file.readBytes() }.getOrNull()
        } else {
            null
        }
    }

    fun deleteLocalFile(localPath: String) {
        if (localPath.isBlank()) return
        runCatching {
            val file = File(localPath)
            if (file.exists()) file.delete()
        }
    }

    private fun readPageCount(file: File): Int {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(1)
    }

    suspend fun renderPdfPage(localPath: String, pageIndex: Int, targetWidthPx: Int = 1240): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = File(localPath)
            if (!file.exists()) return@withContext null
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount == 0) return@use null
                        val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val scale = (targetWidthPx.toFloat() / page.width.toFloat()).coerceIn(0.8f, 3f)
                            val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                            val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                }
            }.getOrNull()
        }

    suspend fun renderPdfThumbnail(localPath: String, pageIndex: Int, targetWidthPx: Int = 220): Bitmap? =
        renderPdfPage(localPath = localPath, pageIndex = pageIndex, targetWidthPx = targetWidthPx)

    suspend fun exportPdfCopyToUri(sourceFile: File, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                if (!sourceFile.exists()) {
                    return@withContext Result.failure(IllegalStateException("Local PDF file not found on this device."))
                }
                val out = context.contentResolver.openOutputStream(destUri)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to write to the selected location."))
                out.use { output ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(output)
                    }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Flattens offline vector annotations (highlighter & ink pen), sticky text notes,
     * handwritten signature stamps, and optional page rotation into a fresh PDF offline.
     */
    suspend fun exportAnnotatedPdf(
        sourceFile: File,
        annotationsByPage: Map<Int, List<PdfStroke>>,
        rotationDegrees: Int,
        title: String,
        notesByPage: Map<Int, List<PdfTextNote>> = emptyMap(),
        signaturesByPage: Map<Int, List<PdfSignaturePlacement>> = emptyMap(),
        signatureStrokes: List<PdfStroke> = emptyList(),
    ): Result<File> = exportCustomPagesPdf(
        sourceFile = sourceFile,
        pageOrderIndices = emptyList(),
        annotationsByPage = annotationsByPage,
        notesByPage = notesByPage,
        signaturesByPage = signaturesByPage,
        signatureStrokes = signatureStrokes,
        rotationDegrees = rotationDegrees,
        title = title,
        fileSuffix = "annotated",
    )

    /**
     * Exports a custom subset and/or reordered sequence of pages with all offline overlays
     * (freehand strokes, sticky text notes, signature stamps, rotation) flattened directly.
     */
    suspend fun exportCustomPagesPdf(
        sourceFile: File,
        pageOrderIndices: List<Int>,
        annotationsByPage: Map<Int, List<PdfStroke>> = emptyMap(),
        notesByPage: Map<Int, List<PdfTextNote>> = emptyMap(),
        signaturesByPage: Map<Int, List<PdfSignaturePlacement>> = emptyMap(),
        signatureStrokes: List<PdfStroke> = emptyList(),
        rotationDegrees: Int = 0,
        title: String,
        fileSuffix: String = "custom",
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists()) {
                return@withContext Result.failure(IllegalStateException("Original PDF not stored on this device."))
            }
            val pdfDoc = PdfDocument()
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val normRot = ((rotationDegrees % 360) + 360) % 360
                    val swapDims = normRot == 90 || normRot == 270
                    val targetIndices = if (pageOrderIndices.isNotEmpty()) {
                        pageOrderIndices.filter { it in 0 until renderer.pageCount }.ifEmpty {
                            (0 until renderer.pageCount).toList()
                        }
                    } else {
                        (0 until renderer.pageCount).toList()
                    }
                    targetIndices.forEachIndexed { outPosition, srcIdx ->
                        renderer.openPage(srcIdx).use { srcPage ->
                            val outW = if (swapDims) srcPage.height else srcPage.width
                            val outH = if (swapDims) srcPage.width else srcPage.height
                            val scale = (1400f / srcPage.width.toFloat()).coerceIn(1.2f, 2.4f)
                            val bmpW = (srcPage.width * scale).toInt().coerceAtLeast(1)
                            val bmpH = (srcPage.height * scale).toInt().coerceAtLeast(1)
                            val pageBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            pageBmp.eraseColor(Color.WHITE)
                            srcPage.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val pageStrokes = annotationsByPage[srcIdx].orEmpty()
                            val pageNotes = notesByPage[srcIdx].orEmpty()
                            val pageSigs = signaturesByPage[srcIdx].orEmpty()

                            if (pageStrokes.isNotEmpty() || pageNotes.isNotEmpty() || (pageSigs.isNotEmpty() && signatureStrokes.isNotEmpty())) {
                                val annotCanvas = android.graphics.Canvas(pageBmp)

                                // 1. Vector highlighter & ink pen strokes
                                pageStrokes.forEach { stroke ->
                                    if (stroke.points.isEmpty()) return@forEach
                                    val baseColor = stroke.colorArgb.toInt()
                                    val alpha = if (stroke.tool == PdfToolKind.HIGHLIGHTER) 96 else 235
                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                                        strokeWidth = (stroke.strokeWidthNorm * bmpW).coerceAtLeast(2f)
                                        style = Paint.Style.STROKE
                                        strokeCap = Paint.Cap.ROUND
                                        strokeJoin = Paint.Join.ROUND
                                    }
                                    val path = android.graphics.Path()
                                    val first = stroke.points.first()
                                    path.moveTo(first.x * bmpW, first.y * bmpH)
                                    if (stroke.points.size == 1) {
                                        path.lineTo(first.x * bmpW + 0.5f, first.y * bmpH + 0.5f)
                                    } else {
                                        for (p in 1 until stroke.points.size) {
                                            val pt = stroke.points[p]
                                            path.lineTo(pt.x * bmpW, pt.y * bmpH)
                                        }
                                    }
                                    annotCanvas.drawPath(path, paint)
                                }

                                // 2. Handwritten signature stamps
                                if (signatureStrokes.isNotEmpty()) {
                                    pageSigs.forEach { placement ->
                                        val boxW = placement.widthNorm * bmpW
                                        val boxH = placement.heightNorm * bmpH
                                        val left = (placement.xNorm * bmpW - boxW / 2f).coerceIn(0f, (bmpW - boxW).coerceAtLeast(0f))
                                        val top = (placement.yNorm * bmpH - boxH / 2f).coerceIn(0f, (bmpH - boxH).coerceAtLeast(0f))
                                        val sigColor = placement.colorArgb.toInt()
                                        signatureStrokes.forEach { stroke ->
                                            if (stroke.points.isEmpty()) return@forEach
                                            val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                                color = Color.argb(245, Color.red(sigColor), Color.green(sigColor), Color.blue(sigColor))
                                                strokeWidth = (boxH * 0.065f).coerceIn(2.5f, 9f)
                                                style = Paint.Style.STROKE
                                                strokeCap = Paint.Cap.ROUND
                                                strokeJoin = Paint.Join.ROUND
                                            }
                                            val path = android.graphics.Path()
                                            val first = stroke.points.first()
                                            path.moveTo(left + first.x * boxW, top + first.y * boxH)
                                            if (stroke.points.size == 1) {
                                                path.lineTo(left + first.x * boxW + 0.5f, top + first.y * boxH + 0.5f)
                                            } else {
                                                for (p in 1 until stroke.points.size) {
                                                    val pt = stroke.points[p]
                                                    path.lineTo(left + pt.x * boxW, top + pt.y * boxH)
                                                }
                                            }
                                            annotCanvas.drawPath(path, sPaint)
                                        }
                                    }
                                }

                                // 3. Sticky text notes rendered as clean callout badges
                                pageNotes.forEach { note ->
                                    val maxCardW = (bmpW * 0.34f).toInt().coerceAtLeast(180)
                                    val pad = 16f
                                    val noteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = Color.rgb(30, 41, 59)
                                        textSize = (bmpW * 0.017f).coerceIn(16f, 28f)
                                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                                    }
                                    val layout = StaticLayout.Builder
                                        .obtain(note.text, 0, note.text.length, noteTextPaint, (maxCardW - (pad * 2).toInt()).coerceAtLeast(100))
                                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                                        .setLineSpacing(1.2f, 1.08f)
                                        .build()
                                    val cardW = (layout.width + pad * 2f).coerceAtMost(maxCardW.toFloat())
                                    val cardH = layout.height + pad * 1.6f
                                    val cx = (note.xNorm * bmpW).coerceIn(cardW / 2f, (bmpW - cardW / 2f).coerceAtLeast(cardW / 2f))
                                    val cy = (note.yNorm * bmpH).coerceIn(cardH / 2f, (bmpH - cardH / 2f).coerceAtLeast(cardH / 2f))
                                    val rect = RectF(cx - cardW / 2f, cy - cardH / 2f, cx + cardW / 2f, cy + cardH / 2f)

                                    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = Color.argb(48, 15, 23, 42)
                                        style = Paint.Style.FILL
                                    }
                                    annotCanvas.drawRoundRect(
                                        RectF(rect.left + 3f, rect.top + 5f, rect.right + 3f, rect.bottom + 5f),
                                        16f,
                                        16f,
                                        shadowPaint,
                                    )
                                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = note.colorArgb.toInt()
                                        style = Paint.Style.FILL
                                    }
                                    annotCanvas.drawRoundRect(rect, 16f, 16f, fillPaint)
                                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = Color.argb(90, 15, 23, 42)
                                        style = Paint.Style.STROKE
                                        strokeWidth = 2f
                                    }
                                    annotCanvas.drawRoundRect(rect, 16f, 16f, borderPaint)

                                    annotCanvas.save()
                                    annotCanvas.translate(rect.left + pad, rect.top + pad * 0.8f)
                                    layout.draw(annotCanvas)
                                    annotCanvas.restore()
                                }
                            }

                            val outPage = pdfDoc.startPage(
                                PdfDocument.PageInfo.Builder(outW, outH, outPosition + 1).create(),
                            )
                            val c = outPage.canvas
                            c.save()
                            if (normRot != 0) {
                                c.translate(outW / 2f, outH / 2f)
                                c.rotate(normRot.toFloat())
                                c.translate(-srcPage.width / 2f, -srcPage.height / 2f)
                            }
                            val dst = RectF(0f, 0f, srcPage.width.toFloat(), srcPage.height.toFloat())
                            c.drawBitmap(pageBmp, null, dst, null)
                            c.restore()
                            pdfDoc.finishPage(outPage)
                            pageBmp.recycle()
                        }
                    }
                }
            }
            val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(36).ifBlank { "document" }
            val outFile = File(variantsDir, "${slug}_${fileSuffix}.pdf")
            FileOutputStream(outFile).use { fos -> pdfDoc.writeTo(fos) }
            pdfDoc.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Generates a polished, publication-ready A4 PDF for a tailored CV variant using native
     * Android PdfDocument APIs (no external libraries required).
     */
    suspend fun exportVariantToPdf(
        variant: CvVariant,
        sourcePdfPath: String = "",
        attachedPageIndices: List<Int> = variant.attachedPageIndices.map { it.toInt() },
        extraCertFiles: List<File> = emptyList(),
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val pdfDoc = PdfDocument()
            val pageW = 595 // A4 points (72 dpi)
            val pageH = 842
            val marginX = 44f
            val contentW = (pageW - marginX * 2).toInt()
            val topMargin = 46f
            val bottomLimit = pageH - 42f

            val cobalt = Color.rgb(37, 74, 133)
            val teal = Color.rgb(13, 148, 136)
            val ink = Color.rgb(26, 37, 56)
            val muted = Color.rgb(86, 102, 126)
            val ruleColor = Color.rgb(214, 222, 234)
            val pillBg = Color.rgb(235, 241, 250)

            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cobalt }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ruleColor
                strokeWidth = 1f
            }
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillBg }

            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 20f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cobalt
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val contactPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 9.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cobalt
                textSize = 10f
                letterSpacing = 0.08f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val rolePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = teal
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 9.6f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val chipTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cobalt
                textSize = 8.6f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = muted
                textSize = 7.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            var pageNumber = 1
            var page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
            var canvas = page.canvas
            var y = topMargin

            fun drawFooter(pNum: Int) {
                val label = "Tailored for ${variant.jobTitle}" +
                    (if (variant.companyName.isNotBlank()) " • ${variant.companyName}" else "") +
                    "  |  Page $pNum"
                canvas.drawText(label, marginX, (pageH - 22).toFloat(), footerPaint)
            }

            fun startNextPage() {
                drawFooter(pageNumber)
                pdfDoc.finishPage(page)
                pageNumber++
                page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
                canvas = page.canvas
                canvas.drawRect(0f, 0f, pageW.toFloat(), 4f, accentPaint)
                y = topMargin
            }

            fun makeLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
                StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(1.5f, 1.15f)
                    .build()

            fun drawBlock(text: String, paint: TextPaint, width: Int = contentW, x: Float = marginX, spacingAfter: Float = 6f) {
                if (text.isBlank()) return
                val layout = makeLayout(text, paint, width)
                if (y + layout.height > bottomLimit) {
                    startNextPage()
                }
                canvas.save()
                canvas.translate(x, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + spacingAfter
            }

            fun drawSectionHeader(title: String) {
                if (y + 38f > bottomLimit) startNextPage()
                y += 10f
                canvas.drawText(title.uppercase(), marginX, y, sectionPaint)
                y += 5f
                canvas.drawLine(marginX, y, pageW - marginX, y, linePaint)
                y += 10f
            }

            // Header Accent Strip
            canvas.drawRect(0f, 0f, pageW.toFloat(), 7f, accentPaint)

            val contactLines = variant.contactHeader.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val candidateName = contactLines.firstOrNull() ?: variant.baseCvTitle.ifBlank { "Candidate Resume" }
            val contactDetails = contactLines.drop(1).joinToString("  •  ")

            drawBlock(candidateName, namePaint, spacingAfter = 3f)
            if (variant.tailoredHeadline.isNotBlank()) {
                drawBlock(variant.tailoredHeadline, headlinePaint, spacingAfter = 4f)
            }
            if (contactDetails.isNotBlank()) {
                drawBlock(contactDetails, contactPaint, spacingAfter = 8f)
            }
            canvas.drawLine(marginX, y, pageW - marginX, y, linePaint)
            y += 6f

            // Summary
            if (variant.tailoredSummary.isNotBlank()) {
                drawSectionHeader("Professional Summary")
                drawBlock(variant.tailoredSummary, bodyPaint, spacingAfter = 6f)
            }

            // Skills Pills
            if (variant.tailoredSkills.isNotEmpty()) {
                drawSectionHeader("Core Competencies & Skills")
                var cx = marginX
                val pillH = 18f
                val gap = 6f
                variant.tailoredSkills.forEach { skill ->
                    val tw = chipTextPaint.measureText(skill)
                    val pw = (tw + 14f).coerceAtMost(contentW.toFloat())
                    if (cx + pw > pageW - marginX) {
                        cx = marginX
                        y += pillH + 5f
                    }
                    if (y + pillH > bottomLimit) {
                        startNextPage()
                        cx = marginX
                    }
                    val rect = RectF(cx, y, cx + pw, y + pillH)
                    canvas.drawRoundRect(rect, 9f, 9f, pillPaint)
                    canvas.drawText(skill, cx + 7f, y + 12.2f, chipTextPaint)
                    cx += pw + gap
                }
                y += pillH + 8f
            }

            // Experience
            val roles = variant.tailoredExperience.map { ExperienceRole.decode(it) }
            if (roles.isNotEmpty()) {
                drawSectionHeader("Relevant Experience")
                roles.forEach { role ->
                    if (y + 52f > bottomLimit) startNextPage()
                    val headerLine = buildString {
                        append(role.role)
                        if (role.company.isNotBlank()) append(" — ${role.company}")
                    }
                    drawBlock(headerLine, rolePaint, spacingAfter = 1f)
                    if (role.period.isNotBlank()) {
                        drawBlock(role.period, metaPaint, spacingAfter = 4f)
                    }
                    role.bullets.forEach { bullet ->
                        drawBlock("•  $bullet", bodyPaint, width = contentW - 10, x = marginX + 6f, spacingAfter = 3f)
                    }
                    y += 5f
                }
            }

            // Projects
            if (variant.tailoredProjects.isNotBlank()) {
                drawSectionHeader("Key Projects & Highlights")
                drawBlock(variant.tailoredProjects, bodyPaint, spacingAfter = 6f)
            }

            // Education
            if (variant.tailoredEducation.isNotBlank()) {
                drawSectionHeader("Education")
                drawBlock(variant.tailoredEducation, bodyPaint, spacingAfter = 6f)
            }

            // Certifications & Licenses (never omitted!)
            if (variant.tailoredCertifications.isNotBlank()) {
                drawSectionHeader("Certifications & Licenses")
                drawBlock(variant.tailoredCertifications, bodyPaint, spacingAfter = 6f)
            }

            // Languages
            if (variant.tailoredLanguages.isNotBlank()) {
                drawSectionHeader("Languages")
                drawBlock(variant.tailoredLanguages, bodyPaint, spacingAfter = 6f)
            }

            // Awards & Honors
            if (variant.tailoredAwards.isNotBlank()) {
                drawSectionHeader("Awards & Honors")
                drawBlock(variant.tailoredAwards, bodyPaint, spacingAfter = 6f)
            }

            // Referees / References
            if (variant.tailoredReferences.isNotBlank()) {
                drawSectionHeader("References")
                drawBlock(variant.tailoredReferences, bodyPaint, spacingAfter = 6f)
            }

            drawFooter(pageNumber)
            pdfDoc.finishPage(page)

            // Append real certificate/supporting pages from the uploaded Base CV PDF
            val cleanIndices = attachedPageIndices.filter { it >= 0 }.distinct().sorted()
            if (sourcePdfPath.isNotBlank() && cleanIndices.isNotEmpty()) {
                val srcFile = File(sourcePdfPath)
                if (srcFile.exists() && srcFile.canRead()) {
                    runCatching {
                        ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                cleanIndices.forEach { idx ->
                                    if (idx in 0 until renderer.pageCount) {
                                        renderer.openPage(idx).use { srcPage ->
                                            val scale = (1400f / srcPage.width.toFloat()).coerceIn(1.0f, 2.2f)
                                            val bmpW = (srcPage.width * scale).toInt().coerceAtLeast(1)
                                            val bmpH = (srcPage.height * scale).toInt().coerceAtLeast(1)
                                            val certBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                            certBmp.eraseColor(Color.WHITE)
                                            srcPage.render(certBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                            pageNumber++
                                            val certPage = pdfDoc.startPage(
                                                PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, pageNumber).create(),
                                            )
                                            certPage.canvas.drawBitmap(
                                                certBmp,
                                                null,
                                                RectF(0f, 0f, srcPage.width.toFloat(), srcPage.height.toFloat()),
                                                null,
                                            )
                                            pdfDoc.finishPage(certPage)
                                            certBmp.recycle()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Append pages from any extra attached certificate PDF files
            extraCertFiles.forEach { extraFile ->
                if (extraFile.exists() && extraFile.canRead()) {
                    runCatching {
                        ParcelFileDescriptor.open(extraFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                for (idx in 0 until renderer.pageCount) {
                                    renderer.openPage(idx).use { srcPage ->
                                        val scale = (1400f / srcPage.width.toFloat()).coerceIn(1.0f, 2.2f)
                                        val bmpW = (srcPage.width * scale).toInt().coerceAtLeast(1)
                                        val bmpH = (srcPage.height * scale).toInt().coerceAtLeast(1)
                                        val certBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                        certBmp.eraseColor(Color.WHITE)
                                        srcPage.render(certBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                        pageNumber++
                                        val certPage = pdfDoc.startPage(
                                            PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, pageNumber).create(),
                                        )
                                        certPage.canvas.drawBitmap(
                                            certBmp,
                                            null,
                                            RectF(0f, 0f, srcPage.width.toFloat(), srcPage.height.toFloat()),
                                            null,
                                        )
                                        pdfDoc.finishPage(certPage)
                                        certBmp.recycle()
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val slug = "${variant.jobTitle}_${variant.companyName}"
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(40)
                .ifBlank { "tailored_cv" }
            val outFile = File(variantsDir, "${slug}_${variant.id.take(8)}.pdf")
            FileOutputStream(outFile).use { fos -> pdfDoc.writeTo(fos) }
            pdfDoc.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sharePdfFile(file: File, subject: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Share CV PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdfFile(activityContext: Context, file: File, jobName: String) {
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Unable to open print destination")
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage ?: "Failed to print PDF")
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    companion object {
        const val MAX_PDF_BYTES = 16 * 1024 * 1024
    }
}
