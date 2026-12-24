package com.example.media

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.UUID

/**
 * Copies a photo chosen from the zero-permission Android Photo Picker into
 * app-private internal storage so status updates remain readable after restart.
 */
object StatusMediaHelper {
    private const val DIR_NAME = "status_media"

    suspend fun persistGalleryImage(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mime = resolver.getType(sourceUri).orEmpty()
                val ext = when {
                    mime.contains("png", ignoreCase = true) -> "png"
                    mime.contains("webp", ignoreCase = true) -> "webp"
                    mime.contains("gif", ignoreCase = true) -> "gif"
                    else -> "jpg"
                }
                val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
                val dest = File(dir, "st_${UUID.randomUUID().toString().take(8)}.$ext")
                val input = resolver.openInputStream(sourceUri)
                    ?: error("Could not read selected image")
                input.use { src ->
                    FileOutputStream(dest).use { out ->
                        src.copyTo(out, bufferSize = 16 * 1024)
                    }
                }
                if (!dest.exists() || dest.length() == 0L) {
                    dest.delete()
                    error("Selected image is empty")
                }
                Uri.fromFile(dest).toString()
            }
        }

    fun deleteLocalStatusFile(mediaUri: String?) {
        if (mediaUri.isNullOrBlank() || !mediaUri.startsWith("file://")) return
        runCatching {
            val file = File(URI(mediaUri))
            if (file.exists() && file.absolutePath.contains("/$DIR_NAME/")) {
                file.delete()
            }
        }
    }
}
