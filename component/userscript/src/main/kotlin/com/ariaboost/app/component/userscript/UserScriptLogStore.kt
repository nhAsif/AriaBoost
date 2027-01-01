package com.ariaboost.app.component.userscript

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * Rotating userscript log store with a configurable size cap (default 100 MB)
 * and automatic 3-day retention pruning on startup.
 */
class UserScriptLogStore(
    private val logFile: File,
    @Volatile var maxStorageBytes: Long = DEFAULT_MAX_BYTES,
    private val retentionDays: Long = DEFAULT_RETENTION_DAYS,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private val _entries = MutableStateFlow<List<UserScriptLogEntry>>(emptyList())
    val entries: StateFlow<List<UserScriptLogEntry>> = _entries.asStateFlow()

    init {
        loadAndPrune()
    }

    fun log(
        scriptId: String,
        scriptName: String,
        message: String,
        level: String = "INFO",
        url: String = "",
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        val entry = UserScriptLogEntry(
            id = UUID.randomUUID().toString(),
            scriptId = scriptId,
            scriptName = scriptName,
            level = level.uppercase(),
            message = message.take(4096),
            url = url,
            timestampMs = timestampMs,
        )
        synchronized(lock) {
            val next = ArrayList(_entries.value)
            next.add(0, entry)
            _entries.value = enforceLimits(next, timestampMs)
            persistLocked()
        }
    }

    fun prune(nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            _entries.value = enforceLimits(_entries.value, nowMs)
            persistLocked()
        }
    }

    fun searchAndPaginate(
        query: String = "",
        scriptIdFilter: String? = null,
        levelFilter: String? = null,
        page: Int = 0,
        pageSize: Int = 50,
    ): Pair<List<UserScriptLogEntry>, Int> {
        val q = query.trim().lowercase()
        val filtered = _entries.value.filter { e ->
            val okScript = scriptIdFilter.isNullOrEmpty() || e.scriptId == scriptIdFilter
            val okLevel = levelFilter.isNullOrEmpty() || e.level.equals(levelFilter, ignoreCase = true)
            val okQuery = q.isEmpty() ||
                e.message.lowercase().contains(q) ||
                e.scriptName.lowercase().contains(q) ||
                e.url.lowercase().contains(q)
            okScript && okLevel && okQuery
        }
        val safePage = page.coerceAtLeast(0)
        val from = (safePage * pageSize).coerceAtMost(filtered.size)
        val to = (from + pageSize).coerceAtMost(filtered.size)
        return filtered.subList(from, to) to filtered.size
    }

    fun deleteMatching(query: String, scriptIdFilter: String? = null, levelFilter: String? = null): Int {
        val q = query.trim().lowercase()
        synchronized(lock) {
            val before = _entries.value.size
            val kept = _entries.value.filterNot { e ->
                val okScript = scriptIdFilter.isNullOrEmpty() || e.scriptId == scriptIdFilter
                val okLevel = levelFilter.isNullOrEmpty() || e.level.equals(levelFilter, ignoreCase = true)
                val okQuery = q.isEmpty() ||
                    e.message.lowercase().contains(q) ||
                    e.scriptName.lowercase().contains(q) ||
                    e.url.lowercase().contains(q)
                okScript && okLevel && okQuery
            }
            _entries.value = kept
            persistLocked()
            return before - kept.size
        }
    }

    fun clearAll() {
        synchronized(lock) {
            _entries.value = emptyList()
            logFile.delete()
        }
    }

    fun estimatedSizeBytes(): Long = if (logFile.exists()) logFile.length() else 0L

    private fun enforceLimits(items: List<UserScriptLogEntry>, nowMs: Long): List<UserScriptLogEntry> {
        val cutoffMs = nowMs - (retentionDays * MILLIS_PER_DAY)
        val retained = items.filter { it.timestampMs >= cutoffMs }
        var totalBytes = 0L
        val result = ArrayList<UserScriptLogEntry>(retained.size)
        for (entry in retained) {
            val approxBytes = (entry.message.length + entry.scriptName.length + entry.url.length + 128).toLong() * 2L
            if (totalBytes + approxBytes > maxStorageBytes && result.isNotEmpty()) break
            result.add(entry)
            totalBytes += approxBytes
        }
        return result
    }

    private fun loadAndPrune() {
        synchronized(lock) {
            val loaded = runCatching {
                if (logFile.exists()) json.decodeFromString<List<UserScriptLogEntry>>(logFile.readText()) else emptyList()
            }.getOrDefault(emptyList())
            _entries.value = enforceLimits(loaded, System.currentTimeMillis())
        }
    }

    private fun persistLocked() {
        runCatching {
            logFile.parentFile?.mkdirs()
            logFile.writeText(json.encodeToString(_entries.value))
        }
    }

    companion object {
        const val DEFAULT_MAX_BYTES = 100L * 1024L * 1024L // 100 MB
        const val DEFAULT_RETENTION_DAYS = 3L
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
    }
}
