package com.rustyfiles.ferry.core

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class StagedOutgoing(
    val batchDir: File,
    val paths: List<String>,
    val displayNames: List<String>,
    val totalBytes: Long,
)

data class ExportedItem(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val locationLabel: String,
)

object FileBridge {
    private const val OUTGOING_ROOT = "outgoing"
    private const val FOLDER_NAME = "Ferry"

    /**
     * Copies content:// URIs into a private staging folder with clean, deduplicated file names
     * so `rf-nearby` can read them with standard file I/O. Always call off the main thread.
     */
    fun stageOutgoingUris(context: Context, uris: List<Uri>): StagedOutgoing {
        val batchDir = File(File(context.cacheDir, OUTGOING_ROOT), UUID.randomUUID().toString())
        batchDir.mkdirs()

        val usedNames = mutableSetOf<String>()
        val paths = mutableListOf<String>()
        val names = mutableListOf<String>()
        var totalBytes = 0L

        for ((index, uri) in uris.withIndex()) {
            val rawName = resolveDisplayName(context, uri, index)
            val uniqueName = deduplicateName(sanitizeFileName(rawName), usedNames)
            val target = File(batchDir, uniqueName)

            val input = context.contentResolver.openInputStream(uri)
                ?: continue
            input.use { stream ->
                FileOutputStream(target).use { out ->
                    val copied = stream.copyTo(out, bufferSize = 256 * 1024)
                    totalBytes += copied
                }
            }
            paths += target.absolutePath
            names += uniqueName
        }

        return StagedOutgoing(
            batchDir = batchDir,
            paths = paths,
            displayNames = names,
            totalBytes = totalBytes,
        )
    }

    fun cleanupStaged(batchDir: File?) {
        if (batchDir == null) return
        runCatching { batchDir.deleteRecursively() }
    }

    /**
     * Exports received files from app-private inbox to public MediaStore folders:
     * images -> Pictures/Ferry, videos -> Movies/Ferry, everything else -> Download/Ferry.
     * Removes the private copy after a successful export to avoid duplicate storage usage.
     */
    fun exportReceivedPaths(context: Context, paths: List<String>): List<ExportedItem> {
        val exported = mutableListOf<ExportedItem>()
        for (rawPath in paths) {
            val file = File(rawPath)
            if (!file.exists()) continue
            if (file.isDirectory) {
                file.walkTopDown()
                    .filter { it.isFile }
                    .forEach { child ->
                        exportSingleFile(context, child)?.let { exported += it }
                    }
                runCatching { file.deleteRecursively() }
            } else {
                exportSingleFile(context, file)?.let { exported += it }
            }
        }
        return exported
    }

    private fun exportSingleFile(context: Context, file: File): ExportedItem? {
        val name = file.name
        val mime = guessMimeType(name)
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportViaMediaStoreQ(context, file, name, mime)
        } else {
            exportLegacy(context, file, name, mime)
        }
        if (result != null) {
            runCatching { file.delete() }
        }
        return result
    }

    private fun exportViaMediaStoreQ(
        context: Context,
        file: File,
        name: String,
        mime: String,
    ): ExportedItem? {
        val resolver = context.contentResolver
        val (collection, relativePath) = when {
            mime.startsWith("image/") ->
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/$FOLDER_NAME"
            mime.startsWith("video/") ->
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/$FOLDER_NAME"
            else ->
                MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(collection, values) ?: return null
        return try {
            val out = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("无法写入系统媒体库")
            out.use { output ->
                FileInputStream(file).use { input ->
                    input.copyTo(output, bufferSize = 256 * 1024)
                }
            }
            val done = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, done, null, null)
            ExportedItem(uri = uri, name = name, mimeType = mime, locationLabel = relativePath)
        } catch (_: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun exportLegacy(
        context: Context,
        file: File,
        name: String,
        mime: String,
    ): ExportedItem? {
        val (baseDir, locationLabel) = when {
            mime.startsWith("image/") ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES) to "${Environment.DIRECTORY_PICTURES}/$FOLDER_NAME"
            mime.startsWith("video/") ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES) to "${Environment.DIRECTORY_MOVIES}/$FOLDER_NAME"
            else ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) to "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME"
        }
        val dir = File(baseDir, FOLDER_NAME)
        dir.mkdirs()
        var target = File(dir, name)
        if (target.exists()) {
            val dot = name.lastIndexOf('.')
            val stem = if (dot > 0) name.substring(0, dot) else name
            val ext = if (dot > 0) name.substring(dot) else ""
            var i = 2
            while (target.exists()) {
                target = File(dir, "$stem ($i)$ext")
                i++
            }
        }
        return runCatching {
            FileInputStream(file).use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, bufferSize = 256 * 1024)
                }
            }
            MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf(mime), null)
            ExportedItem(uri = Uri.fromFile(target), name = target.name, mimeType = mime, locationLabel = locationLabel)
        }.getOrNull()
    }

    private fun resolveDisplayName(context: Context, uri: Uri, index: Int): String {
        val fromCursor = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        if (!fromCursor.isNullOrBlank()) return fromCursor

        val mime = context.contentResolver.getType(uri)
        val ext = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        val base = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "file_${index + 1}"
        return if (!ext.isNullOrBlank() && !base.contains('.')) "$base.$ext" else base
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trimEnd('.')
        return cleaned.ifBlank { "file" }
    }

    private fun deduplicateName(name: String, used: MutableSet<String>): String {
        val lower = name.lowercase(Locale.ROOT)
        if (used.add(lower)) return name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 2
        while (true) {
            val candidate = "$stem ($i)$ext"
            if (used.add(candidate.lowercase(Locale.ROOT))) {
                return candidate
            }
            i++
        }
    }

    private fun guessMimeType(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isEmpty()) return "application/octet-stream"
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "bmp" -> "image/bmp"
            "mp4" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "pdf" -> "application/pdf"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }
}
