package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

object MediaHelper {
    const val ADMIN_EMAIL = "lakminiirosha6@gmail.com"
    private const val MAX_DIMENSION = 720
    private const val MAX_BASE64_LEN = 360_000

    fun normalizeUsername(raw: String): String =
        raw.trim().lowercase().removePrefix("@").replace(Regex("[^a-z0-9_]"), "")

    fun isValidUsername(username: String): Boolean =
        Regex("^[a-z0-9_]{3,24}$").matches(username)

    fun normalizePhoneDigits(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        // Normalize common Sri Lankan local format (07XXXXXXXX -> 947XXXXXXXX)
        return when {
            digits.length == 10 && digits.startsWith("0") -> "94${digits.drop(1)}"
            else -> digits
        }
    }

    fun isValidPhone(raw: String): Boolean {
        val digits = normalizePhoneDigits(raw)
        return digits.length in 9..15
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun phoneHash(rawPhone: String): String = sha256Hex(normalizePhoneDigits(rawPhone))

    suspend fun compressUriToDataUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.applicationContext.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

                var sampleSize = 1
                val maxSrc = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxSrc / sampleSize > MAX_DIMENSION * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalStateException("Could not read photo"))

                val scale = minOf(
                    1f,
                    MAX_DIMENSION.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1)
                )
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val resized = if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                        if (it != decoded) decoded.recycle()
                    }
                } else decoded

                var quality = 72
                var dataUri = ""
                while (quality >= 25) {
                    val out = ByteArrayOutputStream()
                    resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    dataUri = "data:image/jpeg;base64,$encoded"
                    if (dataUri.length <= MAX_BASE64_LEN) break
                    quality -= 12
                }
                resized.recycle()

                if (dataUri.length > MAX_BASE64_LEN) {
                    Result.failure(IllegalArgumentException("Image is too large even after compression."))
                } else {
                    Result.success(dataUri)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeDataUriToBitmap(dataUri: String): Bitmap? {
        if (dataUri.isBlank()) return null
        return try {
            val base64Part = dataUri.substringAfter("base64,", dataUri)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
