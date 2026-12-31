package com.ariaboost.app.integration.downloadengine

import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadTask
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

@Serializable
data class ExportedDownload(
    val url: String,
    val fileName: String = "",
    val saveDir: String = "",
    val headers: List<String> = emptyList(),
    val referer: String = "",
    val userAgent: String = "",
    val cookie: String = "",
    val connections: Int = 8,
    val kind: String = "URI",
)

@Serializable
data class ExportBundle(
    val format: String = "ariaboost-v1",
    val exportedAt: Long = System.currentTimeMillis(),
    val items: List<ExportedDownload> = emptyList(),
)

object DownloadExportImport {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val oneDmKeyRegex = Regex(
        pattern = "^(url|filename|dir|header|referer|user-agent|cookie|connections|kind)=",
        option = RegexOption.IGNORE_CASE,
    )

    fun exportJson(tasks: List<DownloadTask>): String {
        val bundle = ExportBundle(items = tasks.map { it.toExported() })
        return json.encodeToString(bundle)
    }

    fun exportSingleJson(task: DownloadTask): String {
        return json.encodeToString(task.toExported())
    }

    fun exportLinkList(tasks: List<DownloadTask>): String {
        return tasks.mapNotNull { task ->
            task.url.trim().takeIf { it.isNotEmpty() }
        }.joinToString("\n")
    }

    fun export1dmText(tasks: List<DownloadTask>): String {
        return tasks.joinToString("\n\n") { task ->
            buildList {
                add("url=${task.url}")
                if (task.fileName.isNotBlank()) add("filename=${task.fileName}")
                if (task.saveDir.isNotBlank()) add("dir=${task.saveDir}")
                if (task.referer.isNotBlank()) add("referer=${task.referer}")
            }.joinToString("\n")
        }
    }

    fun importAuto(rawText: String): List<AddDownloadRequest> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return emptyList()

        return when {
            trimmed.startsWith("{") -> importJsonObject(trimmed)
            trimmed.startsWith("[") -> importJsonArray(trimmed)
            looksLike1dm(trimmed) -> import1dm(trimmed)
            else -> importLinkList(trimmed)
        }
    }

    fun findLeftoverPartFiles(dir: File, activeTaskNames: Set<String>): List<File> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val entries = runCatching { dir.listFiles() }.getOrNull() ?: return emptyList()
        return entries.filter { file ->
            if (!file.isFile) return@filter false
            val baseName = stripTempSuffix(file.name) ?: return@filter false
            baseName !in activeTaskNames
        }
    }

    private fun importJsonObject(text: String): List<AddDownloadRequest> {
        val bundle = runCatching { json.decodeFromString<ExportBundle>(text) }.getOrNull()
        if (bundle != null && bundle.items.isNotEmpty()) {
            return bundle.items.mapNotNull { it.toRequestOrNull() }
        }
        val single = runCatching { json.decodeFromString<ExportedDownload>(text) }.getOrNull()
        return if (single != null) listOfNotNull(single.toRequestOrNull()) else emptyList()
    }

    private fun importJsonArray(text: String): List<AddDownloadRequest> {
        val items = runCatching { json.decodeFromString<List<ExportedDownload>>(text) }.getOrNull()
            ?: return emptyList()
        return items.mapNotNull { it.toRequestOrNull() }
    }

    private fun looksLike1dm(text: String): Boolean {
        return text.lineSequence()
            .map { it.trim() }
            .any { it.isNotEmpty() && !it.startsWith("#") && oneDmKeyRegex.containsMatchIn(it) }
    }

    private fun import1dm(text: String): List<AddDownloadRequest> {
        val results = mutableListOf<AddDownloadRequest>()
        var url = ""
        var fileName = ""
        var saveDir = ""
        val headers = mutableListOf<String>()
        var referer = ""
        var userAgent = ""
        var cookie = ""
        var connections = 8
        var kind = "URI"

        fun flush() {
            if (url.isNotBlank()) {
                ExportedDownload(
                    url = url,
                    fileName = fileName,
                    saveDir = saveDir,
                    headers = headers.toList(),
                    referer = referer,
                    userAgent = userAgent,
                    cookie = cookie,
                    connections = connections,
                    kind = kind,
                ).toRequestOrNull()?.let(results::add)
            }
            url = ""
            fileName = ""
            saveDir = ""
            headers.clear()
            referer = ""
            userAgent = ""
            cookie = ""
            connections = 8
            kind = "URI"
        }

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flush()
                continue
            }
            if (line.startsWith("#")) continue
            val sep = line.indexOf('=')
            if (sep <= 0) continue
            val key = line.substring(0, sep).trim().lowercase(Locale.US)
            val value = line.substring(sep + 1).trim()
            when (key) {
                "url" -> {
                    if (url.isNotBlank()) flush()
                    url = value
                }
                "filename" -> fileName = value
                "dir" -> saveDir = value
                "header" -> if (value.isNotEmpty()) headers.add(value)
                "referer" -> referer = value
                "user-agent" -> userAgent = value
                "cookie" -> cookie = value
                "connections" -> connections = value.toIntOrNull()?.takeIf { it > 0 } ?: 8
                "kind" -> if (value.isNotEmpty()) kind = value
            }
        }
        flush()
        return results
    }

    private fun importLinkList(text: String): List<AddDownloadRequest> {
        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && DownloadUtils.isAllowedScheme(it) }
            .map { AddDownloadRequest(url = it) }
            .toList()
    }

    private fun DownloadTask.toExported(): ExportedDownload = ExportedDownload(
        url = url,
        fileName = fileName,
        saveDir = saveDir,
        referer = referer,
        connections = connections,
        kind = kind.name,
    )

    private fun ExportedDownload.toRequestOrNull(): AddDownloadRequest? {
        val cleanUrl = url.trim()
        if (!DownloadUtils.isAllowedScheme(cleanUrl)) return null
        val parsedKind = runCatching {
            DownloadKind.valueOf(kind.trim().uppercase(Locale.US))
        }.getOrDefault(DownloadKind.URI)
        return AddDownloadRequest(
            url = cleanUrl,
            fileName = fileName.trim(),
            saveDir = saveDir.trim(),
            headers = headers.filter { it.isNotBlank() },
            referer = referer.trim(),
            userAgent = userAgent.trim(),
            cookie = cookie.trim(),
            connections = if (connections > 0) connections else 8,
            kind = parsedKind,
        )
    }

    private fun stripTempSuffix(fileName: String): String? {
        val lower = fileName.lowercase(Locale.US)
        return when {
            lower.endsWith(".aria2") -> fileName.dropLast(6)
            lower.endsWith(".part") -> fileName.dropLast(5)
            else -> null
        }
    }
}
