package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class EncodedJobImage(
    val bytes: ByteArray,
    val mimeType: String = "image/jpeg",
    val width: Int,
    val height: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncodedJobImage) return false
        return bytes.contentEquals(other.bytes) &&
            mimeType == other.mimeType &&
            width == other.width &&
            height == other.height
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + width
        result = 31 * result + height
        return result
    }
}

/**
 * Safely reads, orients, downscales, and JPEG-compresses job advert screenshots/photos
 * from Photo Picker or Share intents so text remains crisp for Gemini vision while staying
 * well below inline payload limits.
 */
class JobImageReader(private val context: Context) {

    suspend fun loadAndCompress(
        uri: Uri,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY,
    ): Result<EncodedJobImage> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val decoded: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val largest = max(info.size.width, info.size.height)
                    if (largest > maxDimensionPx) {
                        val scale = maxDimensionPx.toFloat() / largest.toFloat()
                        val targetW = (info.size.width * scale).toInt().coerceAtLeast(1)
                        val targetH = (info.size.height * scale).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: return@withContext Result.failure(
                    IllegalStateException("Could not open the selected image."),
                )
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext Result.failure(
                        IllegalArgumentException("The selected file is not a valid image."),
                    )
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(
                    IllegalStateException("Could not decode the selected image."),
                )
            }

            try {
                val out = ByteArrayOutputStream()
                val ok = decoded.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                if (!ok) {
                    return@withContext Result.failure(
                        IllegalStateException("Failed to prepare image for scanning."),
                    )
                }
                val bytes = out.toByteArray()
                if (bytes.isEmpty() || bytes.size > MAX_PAYLOAD_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Image is too large or empty. Try a cropped screenshot."),
                    )
                }
                Result.success(
                    EncodedJobImage(
                        bytes = bytes,
                        mimeType = "image/jpeg",
                        width = decoded.width,
                        height = decoded.height,
                    ),
                )
            } finally {
                decoded.recycle()
            }
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Lost permission to read the image. Please pick it again.", e))
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Image resolution is too large. Please try a smaller screenshot.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to read the job image.", e))
        }
    }

    companion object {
        const val DEFAULT_MAX_DIMENSION_PX = 1600
        const val DEFAULT_JPEG_QUALITY = 86
        const val MAX_PAYLOAD_BYTES = 12 * 1024 * 1024

        internal fun calculateSampleSize(
            rawWidth: Int,
            rawHeight: Int,
            maxDimensionPx: Int,
        ): Int {
            var sampleSize = 1
            var halfW = rawWidth
            var halfH = rawHeight
            while (max(halfW, halfH) > maxDimensionPx) {
                sampleSize *= 2
                halfW /= 2
                halfH /= 2
            }
            return sampleSize.coerceAtLeast(1)
        }
    }
}
