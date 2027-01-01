package com.ariaboost.app.component.system

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

data class DiagnosticEvent(
    val timestampMs: Long,
    val tag: String,
    val message: String,
)

/**
 * Privacy-preserving ring buffer for download diagnostics.
 * Disabled by default; strictly strips URLs and filenames/paths before storing.
 */
object DiagnosticsLogger {
    private const val MAX_EVENTS = 500
    private val lock = ReentrantReadWriteLock()
    private val buffer = ArrayDeque<DiagnosticEvent>(MAX_EVENTS)

    @Volatile
    var enabled: Boolean = false

    private val urlRegex = Regex("""https?://[^\s"'<>]+|ftp://[^\s"'<>]+|magnet:\?[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val pathRegex = Regex("""(?:/storage|/sdcard|/data|content://|file://)[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val filenameRegex = Regex("""\b[\w\-]+\.(?:mp4|mkv|avi|webm|mp3|m4a|flac|wav|zip|rar|7z|tar|gz|apk|apks|xapk|pdf|epub|iso|bin|exe|dmg|torrent|srt|vtt|m3u8|mpd)\b""", RegexOption.IGNORE_CASE)

    fun redact(raw: String): String {
        return raw
            .replace(urlRegex, "[REDACTED_URL]")
            .replace(pathRegex, "[REDACTED_PATH]")
            .replace(filenameRegex, "[REDACTED_FILE]")
    }

    fun log(tag: String, message: String) {
        if (!enabled) return
        val sanitizedTag = redact(tag).take(48)
        val sanitizedMsg = redact(message).take(512)
        lock.write {
            if (buffer.size >= MAX_EVENTS) {
                buffer.removeFirst()
            }
            buffer.addLast(DiagnosticEvent(System.currentTimeMillis(), sanitizedTag, sanitizedMsg))
        }
    }

    fun snapshot(): List<DiagnosticEvent> = lock.read { buffer.toList() }

    fun clear() = lock.write { buffer.clear() }

    fun formatForShare(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        val events = snapshot()
        if (events.isEmpty()) return "AriaBoost Diagnostics (no events recorded)"
        return buildString {
            appendLine("AriaBoost Diagnostics (${events.size} events)")
            appendLine("Note: URLs, file paths, and filenames are automatically redacted.")
            appendLine()
            events.forEach { ev ->
                append(fmt.format(Date(ev.timestampMs)))
                append(" [")
                append(ev.tag)
                append("] ")
                appendLine(ev.message)
            }
        }
    }
}
