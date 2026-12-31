package app.ariaboost.core.system

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.documentfile.provider.DocumentFile
import app.ariaboost.core.data.DownloadTask
import java.io.File
import java.io.FileInputStream
import java.io.IOException

object StorageHelper {
    fun getAvailableBytes(path: File): Long {
        return runCatching {
            val target = if (path.exists()) path else path.parentFile ?: Environment.getExternalStorageDirectory()
            val stat = StatFs(target.absolutePath)
            stat.availableBytes
        }.getOrDefault(Long.MAX_VALUE)
    }

    fun hasEnoughSpace(targetDir: File, expectedBytes: Long, isSafRoute: Boolean): Boolean {
        if (expectedBytes <= 0L) return true
        val needed = if (isSafRoute) expectedBytes * 2L else expectedBytes
        return getAvailableBytes(targetDir) >= needed
    }

    fun scanIntoMediaStore(context: Context, file: File) {
        if (!file.exists()) return
        runCatching {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                null,
                null,
            )
        }
    }

    fun describeSafUri(context: Context, uriString: String?): String {
        if (uriString.isNullOrBlank()) return "Downloads/AriaBoost"
        return runCatching {
            val uri = Uri.parse(uriString)
            val doc = DocumentFile.fromTreeUri(context, uri)
            doc?.name ?: uri.lastPathSegment?.substringAfter(':') ?: "Selected folder"
        }.getOrDefault("Selected folder")
    }

    fun copyToSafAndVerify(context: Context, task: DownloadTask, sourceFile: File): Result<String> = runCatching {
        val treeUriString = task.safTreeUri ?: throw IOException("No destination folder configured.")
        val treeUri = Uri.parse(treeUriString)
        val treeDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IOException("Cannot access selected folder. Pick it again in Settings.")
        val mime = guessMimeType(task.fileName)
        val existing = treeDoc.findFile(task.fileName)
        val destDoc = existing?.takeIf { it.isFile }
            ?: treeDoc.createFile(mime, task.fileName)
            ?: throw IOException("Could not create file in selected folder.")

        val expectedSize = sourceFile.length()
        var copied = 0L
        context.contentResolver.openOutputStream(destDoc.uri, "wt")?.use { out ->
            FileInputStream(sourceFile).use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    copied += read
                }
                out.flush()
            }
        } ?: throw IOException("Failed to open destination stream.")

        if (copied != expectedSize) {
            runCatching { destDoc.delete() }
            throw IOException("Verification failed ($copied of $expectedSize bytes copied).")
        }
        destDoc.uri.toString()
    }

    private fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
    }
}
