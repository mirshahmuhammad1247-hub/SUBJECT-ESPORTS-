package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageUtils {
    private const val MAX_BASE64_LENGTH = 390_000

    suspend fun uriToCompressedBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 800,
        quality: Int = 72
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val decoded = decodeBitmapFromUri(resolver, uri, maxDimension)
                ?: error("Could not read this image. Please choose a JPG or PNG screenshot.")

            try {
                var targetDim = maxDimension
                var workingBitmap: Bitmap? = null
                var encoded = ""

                while (targetDim >= 260) {
                    val current = scaleToMaxDimension(decoded, targetDim)
                    if (workingBitmap != null && workingBitmap !== decoded) {
                        workingBitmap.recycle()
                    }
                    workingBitmap = current

                    var currentQuality = quality
                    while (currentQuality >= 25) {
                        val out = ByteArrayOutputStream()
                        current.compress(Bitmap.CompressFormat.JPEG, currentQuality, out)
                        val bytes = out.toByteArray()
                        val candidate = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        encoded = candidate
                        if (candidate.length <= MAX_BASE64_LENGTH) {
                            if (workingBitmap !== decoded) workingBitmap.recycle()
                            return@runCatching encoded
                        }
                        currentQuality -= 15
                    }
                    targetDim = (targetDim * 0.72f).toInt()
                }

                if (workingBitmap != null && workingBitmap !== decoded) {
                    workingBitmap.recycle()
                }
                if (encoded.isBlank() || encoded.length > 445_000) {
                    error("Image is too large even after compression. Try a cropped screenshot.")
                }
                encoded
            } finally {
                if (!decoded.isRecycled) decoded.recycle()
            }
        }
    }

    private fun decodeBitmapFromUri(
        resolver: android.content.ContentResolver,
        uri: Uri,
        maxDimension: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoderResult = runCatching {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxDimension * 2) {
                        val ratio = (maxDimension * 2).toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).toInt().coerceAtLeast(1),
                            (h * ratio).toInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (decoderResult != null) return decoderResult
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: error("Unable to open the selected image.")

        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) {
            // Try direct stream decode in case stream didn't support bounds pre-pass
            return resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }

        var sampleSize = 1
        while (max(origW / sampleSize, origH / sampleSize) > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun scaleToMaxDimension(source: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDimension) return source
        val scale = maxDimension.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1),
            true
        )
    }

    fun base64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

fun ImageBitmap.aspectRatioClamped(minRatio: Float = 0.45f, maxRatio: Float = 2.6f): Float {
    if (height <= 0 || width <= 0) return 16f / 9f
    return (width.toFloat() / height.toFloat()).coerceIn(minRatio, maxRatio)
}
