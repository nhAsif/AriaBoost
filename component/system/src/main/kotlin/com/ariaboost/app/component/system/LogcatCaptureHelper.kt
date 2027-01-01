package com.ariaboost.app.component.system

import android.content.Context
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Captures app-scoped logcat output directly to a private file for viewing or sharing.
 */
object LogcatCaptureHelper {
    suspend fun captureToFile(context: Context, maxLines: Int = 600): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "logs").apply { mkdirs() }
        val outFile = File(dir, "ariaboost_logcat_${System.currentTimeMillis()}.txt")
        val pid = Process.myPid().toString()
        val lines = runCatching {
            val process = ProcessBuilder("logcat", "-d", "-t", maxLines.toString(), "--pid=$pid")
                .redirectErrorStream(true)
                .start()
            process.inputStream.bufferedReader().use { it.readLines() }.also {
                process.waitFor()
            }
        }.getOrElse { err ->
            listOf("Failed to capture logcat: ${err.message}")
        }
        outFile.writeText(lines.joinToString("\n"))
        outFile
    }
}
