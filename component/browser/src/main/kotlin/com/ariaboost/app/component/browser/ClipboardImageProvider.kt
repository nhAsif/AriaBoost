package com.ariaboost.app.component.browser

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Temporary ContentProvider exposing pasted/local images for reverse image search.
 * Adapted from dmsource StartPageClipboardImageProvider.
 */
class ClipboardImageProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val entry = lookup(uri) ?: return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols)
        val row = cols.map { col ->
            when (col) {
                OpenableColumns.DISPLAY_NAME -> entry.displayName
                OpenableColumns.SIZE -> entry.file.length()
                else -> null
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun getType(uri: Uri): String? = lookup(uri)?.mimeType

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val entry = lookup(uri) ?: return null
        return ParcelFileDescriptor.open(entry.file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    data class Entry(
        val file: File,
        val displayName: String,
        val mimeType: String,
    )

    companion object {
        private val entries = ConcurrentHashMap<String, Entry>()

        fun authority(context: Context): String = "${context.packageName}.clipboardimage"

        fun registerBytes(
            context: Context,
            bytes: ByteArray,
            mimeType: String = "image/png",
            displayName: String = "clipboard_image.png",
        ): Uri {
            val dir = File(context.cacheDir, "clipboard_images").apply { mkdirs() }
            val ext = mimeType.substringAfter('/', "png").ifBlank { "png" }
            val token = UUID.randomUUID().toString()
            val file = File(dir, "$token.$ext")
            file.writeBytes(bytes)
            entries[token] = Entry(file = file, displayName = displayName, mimeType = mimeType)
            return Uri.Builder()
                .scheme("content")
                .authority(authority(context))
                .appendPath(token)
                .build()
        }

        fun clear(uri: Uri) {
            val token = uri.lastPathSegment ?: return
            val removed = entries.remove(token) ?: return
            runCatching { removed.file.delete() }
        }

        fun clearAll() {
            val snapshot = entries.values.toList()
            entries.clear()
            snapshot.forEach { runCatching { it.file.delete() } }
        }

        private fun lookup(uri: Uri): Entry? {
            val token = uri.lastPathSegment ?: return null
            val entry = entries[token] ?: return null
            return if (entry.file.exists()) entry else null
        }
    }
}
