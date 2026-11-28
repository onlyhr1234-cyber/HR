package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

object MediaUtils {
    private const val MAX_AVATAR_DIM = 180
    private const val MAX_AVATAR_BASE64_LEN = 140_000

    suspend fun compressImageUriToDataUrl(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

                val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while (maxSide / sampleSize > MAX_AVATAR_DIM * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@runCatching null

                val scale = minOf(
                    MAX_AVATAR_DIM.toFloat() / decoded.width.coerceAtLeast(1),
                    MAX_AVATAR_DIM.toFloat() / decoded.height.coerceAtLeast(1),
                    1f
                )
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }

                var quality = 75
                var encoded: String
                do {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    encoded = "data:image/jpeg;base64,$b64"
                    quality -= 15
                } while (encoded.length > MAX_AVATAR_BASE64_LEN && quality >= 20)

                scaled.recycle()
                if (encoded.length <= MAX_AVATAR_BASE64_LEN) encoded else null
            }.getOrNull()
        }

    fun decodeAvatarDataUrl(dataUrl: String?): ImageBitmap? {
        if (dataUrl.isNullOrBlank()) return null
        return runCatching {
            val base64Part = dataUrl.substringAfter("base64,", dataUrl)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    data class CopiedVideoResult(
        val localPath: String,
        val durationSec: Long
    )

    suspend fun copyVideoToAppStorage(context: Context, uri: Uri): CopiedVideoResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "hr_videos").apply { mkdirs() }
                val outFile = File(dir, "${UUID.randomUUID()}.mp4")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching null

                val durationMs = runCatching {
                    val retriever = MediaMetadataRetriever()
                    retriever.setDataSource(outFile.absolutePath)
                    val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15_000L
                    retriever.release()
                    dur
                }.getOrDefault(15_000L)

                val durationSec = (durationMs / 1000L).coerceIn(1L, 180L)
                CopiedVideoResult(localPath = outFile.absolutePath, durationSec = durationSec)
            }.getOrNull()
        }
}
