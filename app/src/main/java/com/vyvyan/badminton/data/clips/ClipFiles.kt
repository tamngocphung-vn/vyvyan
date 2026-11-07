package com.vyvyan.badminton.data.clips

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class ImportedClip(val fileName: String, val durationMs: Long, val sizeBytes: Long)

/**
 * The video files. They live in no-backup storage: Android's auto-backup has a size limit, and going over it
 * could stop the training history from being backed up.
 */
class ClipFiles @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val directory: File get() = File(context.noBackupFilesDir, "clips").apply { mkdirs() }

    fun path(fileName: String): String = File(directory, fileName).path

    /** Copies the video in, so it stays even if the original is deleted. Null if it can't be read as a video. */
    suspend fun import(sourceUri: String): ImportedClip? = withContext(Dispatchers.IO) {
        val name = UUID.randomUUID().toString()
        val partial = File(directory, "$name.partial")
        try {
            val copied = context.contentResolver.openInputStream(sourceUri.toUri())?.use { input ->
                partial.outputStream().use { input.copyTo(it) }
                true
            } ?: false
            val duration = if (copied) durationOf(partial) else null
            val finished = File(directory, name)
            if (duration != null && partial.renameTo(finished)) ImportedClip(name, duration, finished.length()) else null
        } catch (_: java.io.IOException) {
            null
        } catch (_: SecurityException) {
            null
        } finally {
            partial.delete()
        }
    }

    suspend fun delete(fileName: String) {
        withContext(Dispatchers.IO) { File(directory, fileName).delete() }
    }

    private fun durationOf(file: File): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != null
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { hasVideo && it > 0 }
        } catch (_: RuntimeException) {
            null // the platform throws this for files it can't read
        } finally {
            retriever.release()
        }
    }
}
