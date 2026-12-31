package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

data class CompressedProfilePhoto(
    val bytes: ByteArray,
    val dataUri: String,
    val localFile: File,
)

/**
 * Pure JVM-safe helper for JPEG Base64 data URI encoding/decoding and validation.
 */
object DataUriCodec {
    const val JPEG_PREFIX = "data:image/jpeg;base64,"
    const val MAX_RAW_BYTES = 110_000
    const val MAX_DATA_URI_LEN = 165_000

    fun isValidJpegDataUri(uri: String?): Boolean {
        if (uri.isNullOrBlank() || uri.length > MAX_DATA_URI_LEN) return false
        return uri.startsWith(JPEG_PREFIX) && uri.length > JPEG_PREFIX.length
    }

    fun stripPrefix(dataUri: String): String =
        dataUri.removePrefix(JPEG_PREFIX)
}

class ProfileImageStore(private val context: Context) {

    private fun localFileFor(uid: String): File {
        val safeUid = uid.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
        return File(context.filesDir, "profile_$safeUid.jpg")
    }

    fun loadLocalBytes(uid: String): ByteArray? {
        if (uid.isBlank()) return null
        val file = localFileFor(uid)
        return if (file.exists() && file.length() in 1..DataUriCodec.MAX_RAW_BYTES.toLong()) {
            runCatching { file.readBytes() }.getOrNull()
        } else {
            null
        }
    }

    fun saveLocalBytes(uid: String, bytes: ByteArray) {
        if (uid.isBlank() || bytes.isEmpty() || bytes.size > DataUriCodec.MAX_RAW_BYTES) return
        runCatching {
            localFileFor(uid).writeBytes(bytes)
        }
    }

    fun deleteLocal(uid: String) {
        if (uid.isBlank()) return
        runCatching {
            val file = localFileFor(uid)
            if (file.exists()) file.delete()
        }
    }

    fun decodeDataUriToBytes(dataUri: String?): ByteArray? {
        if (!DataUriCodec.isValidJpegDataUri(dataUri)) return null
        return runCatching {
            val base64 = DataUriCodec.stripPrefix(dataUri!!)
            val decoded = Base64.decode(base64, Base64.NO_WRAP)
            if (decoded.isNotEmpty() && decoded.size <= DataUriCodec.MAX_RAW_BYTES) decoded else null
        }.getOrNull()
    }

    suspend fun compressUriToJpegDataUri(sourceUri: Uri, maxDim: Int = 360): Result<Pair<ByteArray, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                    ?: error("Could not read selected image.")
                val decoded = decodeSampledBitmap(rawBytes, maxDim = maxDim)
                    ?: error("Unsupported or corrupted image file.")

                var targetBitmap = scaleDownIfNeeded(decoded, maxDim = maxDim)
                var quality = 80
                var jpegBytes = compressJpeg(targetBitmap, quality)

                while (jpegBytes.size > DataUriCodec.MAX_RAW_BYTES && quality > 30) {
                    quality -= 12
                    jpegBytes = compressJpeg(targetBitmap, quality)
                }

                if (jpegBytes.size > DataUriCodec.MAX_RAW_BYTES) {
                    val smaller = scaleDownIfNeeded(targetBitmap, maxDim = 200)
                    if (smaller !== targetBitmap) {
                        targetBitmap.recycle()
                        targetBitmap = smaller
                    }
                    jpegBytes = compressJpeg(targetBitmap, 55)
                }

                if (targetBitmap !== decoded) targetBitmap.recycle()
                decoded.recycle()

                require(jpegBytes.size in 1..DataUriCodec.MAX_RAW_BYTES) {
                    "Image is still too large after compression. Please pick a simpler photo."
                }
                val dataUri = DataUriCodec.JPEG_PREFIX + Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                require(dataUri.length <= DataUriCodec.MAX_DATA_URI_LEN) {
                    "Compressed image exceeded free cloud limit."
                }
                jpegBytes to dataUri
            }
        }

    suspend fun compressAndCache(uid: String, sourceUri: Uri): Result<CompressedProfilePhoto> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(uid.isNotBlank()) { "Sign in before saving a profile photo." }
                val (jpegBytes, dataUri) = compressUriToJpegDataUri(sourceUri, maxDim = 256).getOrThrow()
                val file = localFileFor(uid)
                file.writeBytes(jpegBytes)
                CompressedProfilePhoto(bytes = jpegBytes, dataUri = dataUri, localFile = file)
            }
        }

    private fun decodeSampledBitmap(rawBytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}
