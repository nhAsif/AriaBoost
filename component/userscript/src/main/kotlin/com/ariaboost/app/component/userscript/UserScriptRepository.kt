package com.ariaboost.app.component.userscript

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class UserScriptRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val rootDir: File get() = File(context.filesDir, "userscripts").also { it.mkdirs() }
    val scriptsDir: File get() = File(rootDir, "scripts").also { it.mkdirs() }
    private val indexFile: File get() = File(rootDir, "index.json")

    val storage: UserScriptStorage = UserScriptStorage(File(rootDir, "kv_storage"))
    val permissions: UserScriptPermissionStore = UserScriptPermissionStore(File(rootDir, "permissions.json"))
    val logStore: UserScriptLogStore = UserScriptLogStore(File(rootDir, "logs.json"))

    private val _scripts = MutableStateFlow(loadIndex())
    val scripts: StateFlow<List<InstalledUserScript>> = _scripts.asStateFlow()

    private val _menuCommands = MutableStateFlow<List<UserScriptMenuCommand>>(emptyList())
    val menuCommands: StateFlow<List<UserScriptMenuCommand>> = _menuCommands.asStateFlow()

    private fun scriptSourceFile(id: String): File = File(scriptsDir, "$id.user.js")

    fun getSource(id: String): String =
        runCatching {
            val f = scriptSourceFile(id)
            if (f.exists()) f.readText() else ""
        }.getOrDefault("")

    fun installFromSource(source: String, sourceUrl: String = ""): InstalledUserScript {
        val meta = UserScriptMetadataParser.parse(source)
        val existing = _scripts.value.firstOrNull {
            it.metadata.name == meta.name && it.metadata.namespace == meta.namespace
        }
        val now = System.currentTimeMillis()
        val id = existing?.id ?: UUID.randomUUID().toString()
        scriptSourceFile(id).writeText(source)

        val entry = if (existing != null) {
            existing.copy(
                metadata = meta,
                sourceUrl = sourceUrl.ifBlank { existing.sourceUrl },
                dateUpdatedMs = now,
            )
        } else {
            InstalledUserScript(
                id = id,
                metadata = meta,
                enabled = true,
                sourceUrl = sourceUrl,
                dateAddedMs = now,
                dateUpdatedMs = now,
            )
        }
        val next = if (existing != null) {
            _scripts.value.map { if (it.id == id) entry else it }
        } else {
            _scripts.value + entry
        }
        saveIndex(next)
        logStore.log(id, meta.name, if (existing != null) "Updated to v${meta.version}" else "Installed v${meta.version}", "INFO", sourceUrl)
        return entry
    }

    fun setEnabled(id: String, enabled: Boolean) {
        saveIndex(_scripts.value.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    fun setAllEnabled(enabled: Boolean) {
        saveIndex(_scripts.value.map { it.copy(enabled = enabled) })
    }

    fun incrementExecutionCount(id: String) {
        saveIndex(_scripts.value.map { if (it.id == id) it.copy(executionCount = it.executionCount + 1) else it })
    }

    fun deleteScript(id: String, clearPersistentData: Boolean = true) {
        scriptSourceFile(id).delete()
        if (clearPersistentData) {
            storage.clearScript(id)
            permissions.deleteScript(id)
        }
        _menuCommands.value = _menuCommands.value.filterNot { it.scriptId == id }
        saveIndex(_scripts.value.filterNot { it.id == id })
    }

    fun deleteAll(clearPersistentData: Boolean = true) {
        scriptsDir.listFiles()?.forEach { it.delete() }
        if (clearPersistentData) {
            storage.clearAll()
            permissions.clearAll()
        }
        _menuCommands.value = emptyList()
        saveIndex(emptyList())
    }

    fun clearAllPersistentData() {
        storage.clearAll()
        logStore.clearAll()
    }

    fun exportScript(id: String): String = getSource(id)

    fun exportAllBundle(): String {
        val map = _scripts.value.associate { it.id to getSource(it.id) }
        return json.encodeToString(map)
    }

    fun importBundle(bundleJson: String): Int {
        val map = runCatching { json.decodeFromString<Map<String, String>>(bundleJson) }.getOrNull()
        if (map != null) {
            map.values.forEach { installFromSource(it) }
            return map.size
        }
        if (bundleJson.contains("==UserScript==")) {
            installFromSource(bundleJson)
            return 1
        }
        return 0
    }

    fun matchingScriptsForUrl(url: String, runAt: UserScriptRunAt? = null): List<InstalledUserScript> =
        _scripts.value.filter { script ->
            script.enabled &&
                (runAt == null || script.metadata.runAt == runAt) &&
                UserScriptMetadataParser.matchesUrl(script.metadata, url)
        }

    fun registerMenuCommand(scriptId: String, scriptName: String, title: String, accessKey: String = ""): String {
        val id = "${scriptId}_${title.hashCode()}"
        val existing = _menuCommands.value.filterNot { it.id == id }
        _menuCommands.value = existing + UserScriptMenuCommand(id, scriptId, scriptName, title, accessKey)
        return id
    }

    fun unregisterMenuCommand(commandId: String) {
        _menuCommands.value = _menuCommands.value.filterNot { it.id == commandId }
    }

    fun clearMenuCommandsForPage() {
        _menuCommands.value = emptyList()
    }

    fun query(
        search: String = "",
        sortMode: UserScriptSortMode = UserScriptSortMode.NAME,
        ascending: Boolean = true,
    ): List<InstalledUserScript> {
        val q = search.trim().lowercase()
        val filtered = _scripts.value.filter { s ->
            q.isEmpty() ||
                s.metadata.name.lowercase().contains(q) ||
                s.metadata.description.lowercase().contains(q) ||
                s.metadata.author.lowercase().contains(q)
        }
        val sorted = when (sortMode) {
            UserScriptSortMode.NAME -> filtered.sortedBy { it.metadata.name.lowercase() }
            UserScriptSortMode.DATE_ADDED -> filtered.sortedBy { it.dateAddedMs }
            UserScriptSortMode.DATE_UPDATED -> filtered.sortedBy { it.dateUpdatedMs }
            UserScriptSortMode.EXECUTION_COUNT -> filtered.sortedBy { it.executionCount }
        }
        return if (ascending) sorted else sorted.reversed()
    }

    private fun loadIndex(): List<InstalledUserScript> =
        runCatching {
            if (!indexFile.exists()) emptyList()
            else json.decodeFromString<List<InstalledUserScript>>(indexFile.readText())
        }.getOrDefault(emptyList())

    private fun saveIndex(next: List<InstalledUserScript>) {
        _scripts.value = next
        runCatching {
            indexFile.parentFile?.mkdirs()
            indexFile.writeText(json.encodeToString(next))
        }
    }
}
