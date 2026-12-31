package com.ariaboost.app.component.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException

object FileOperationsHelper {
    fun renameFile(
        context: Context,
        saveDir: String,
        safTreeUri: String?,
        oldName: String,
        newName: String,
    ): Result<String> = runCatching {
        val cleanName = newName.trim()
        require(cleanName.isNotEmpty()) { "New filename cannot be empty." }
        if (!safTreeUri.isNullOrBlank()) {
            val tree = DocumentFile.fromTreeUri(context, Uri.parse(safTreeUri))
                ?: throw IOException("Cannot access SAF folder.")
            val doc = tree.findFile(oldName) ?: throw IOException("File not found: $oldName")
            if (!doc.renameTo(cleanName)) throw IOException("Failed to rename $oldName to $cleanName")
            cleanName
        } else {
            val src = File(saveDir, oldName)
            val dst = File(saveDir, cleanName)
            if (!src.exists()) throw IOException("File not found: ${src.absolutePath}")
            if (!src.renameTo(dst)) throw IOException("Failed to rename file.")
            StorageHelper.scanIntoMediaStore(context, dst)
            cleanName
        }
    }

    fun copyFile(
        context: Context,
        sourceFile: File,
        targetDir: File,
        targetName: String = sourceFile.name,
    ): Result<File> = runCatching {
        if (!sourceFile.exists()) throw IOException("Source file does not exist.")
        targetDir.mkdirs()
        val dst = File(targetDir, targetName)
        sourceFile.copyTo(dst, overwrite = true)
        StorageHelper.scanIntoMediaStore(context, dst)
        dst
    }

    fun moveFile(
        context: Context,
        sourceFile: File,
        targetDir: File,
        targetName: String = sourceFile.name,
    ): Result<File> = runCatching {
        if (!sourceFile.exists()) throw IOException("Source file does not exist.")
        targetDir.mkdirs()
        val dst = File(targetDir, targetName)
        val moved = sourceFile.renameTo(dst)
        if (!moved) {
            sourceFile.copyTo(dst, overwrite = true)
            if (dst.length() != sourceFile.length()) {
                dst.delete()
                throw IOException("Move verification failed.")
            }
            sourceFile.delete()
        }
        StorageHelper.scanIntoMediaStore(context, dst)
        dst
    }
}
