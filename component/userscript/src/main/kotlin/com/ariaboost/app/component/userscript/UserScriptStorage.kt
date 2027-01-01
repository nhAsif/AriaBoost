package com.ariaboost.app.component.userscript

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent per-script KV storage (GM_getValue / GM_setValue / GM_deleteValue / GM_listValues
 * + batch variants) with cross-tab value-change listener notifications.
 */
class UserScriptStorage(private val storageDir: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val cache = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()
    private val listeners = CopyOnWriteListenerMap()
    private val tabData = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()

    init {
        storageDir.mkdirs()
    }

    private fun scriptFile(scriptId: String): File =
        File(storageDir, "${scriptId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json")

    private fun mapFor(scriptId: String): ConcurrentHashMap<String, String> =
        cache.getOrPut(scriptId) {
            val file = scriptFile(scriptId)
            val loaded = runCatching {
                if (file.exists()) json.decodeFromString<Map<String, String>>(file.readText()) else emptyMap()
            }.getOrDefault(emptyMap())
            ConcurrentHashMap(loaded)
        }

    private fun persist(scriptId: String, map: Map<String, String>) {
        runCatching {
            storageDir.mkdirs()
            scriptFile(scriptId).writeText(json.encodeToString(map))
        }
    }

    fun getValue(scriptId: String, key: String, defaultValueJson: String? = null): String? =
        mapFor(scriptId)[key] ?: defaultValueJson

    fun setValue(scriptId: String, key: String, valueJson: String) {
        val map = mapFor(scriptId)
        val oldVal = map.put(key, valueJson)
        persist(scriptId, map)
        if (oldVal != valueJson) {
            listeners.notify(scriptId, key, oldVal, valueJson)
        }
    }

    fun deleteValue(scriptId: String, key: String) {
        val map = mapFor(scriptId)
        val oldVal = map.remove(key)
        if (oldVal != null) {
            persist(scriptId, map)
            listeners.notify(scriptId, key, oldVal, null)
        }
    }

    fun listValues(scriptId: String): List<String> = mapFor(scriptId).keys.sorted()

    fun getValues(scriptId: String, keys: List<String>): Map<String, String?> {
        val map = mapFor(scriptId)
        return keys.associateWith { map[it] }
    }

    fun setValues(scriptId: String, values: Map<String, String>) {
        val map = mapFor(scriptId)
        val changed = mutableListOf<Triple<String, String?, String>>()
        values.forEach { (k, v) ->
            val old = map.put(k, v)
            if (old != v) changed += Triple(k, old, v)
        }
        persist(scriptId, map)
        changed.forEach { (k, old, newV) -> listeners.notify(scriptId, k, old, newV) }
    }

    fun deleteValues(scriptId: String, keys: List<String>) {
        val map = mapFor(scriptId)
        val removed = mutableListOf<Pair<String, String>>()
        keys.forEach { k -> map.remove(k)?.let { removed += k to it } }
        if (removed.isNotEmpty()) {
            persist(scriptId, map)
            removed.forEach { (k, old) -> listeners.notify(scriptId, k, old, null) }
        }
    }

    fun clearScript(scriptId: String) {
        cache.remove(scriptId)
        scriptFile(scriptId).delete()
    }

    fun clearAll() {
        cache.clear()
        storageDir.listFiles()?.forEach { it.delete() }
        tabData.clear()
    }

    fun addChangeListener(
        scriptId: String,
        key: String,
        listenerId: String,
        callback: (key: String, oldValue: String?, newValue: String?) -> Unit,
    ) {
        listeners.add(scriptId, key, listenerId, callback)
    }

    fun removeChangeListener(scriptId: String, listenerId: String) {
        listeners.remove(scriptId, listenerId)
    }

    // Per-tab storage (GM_getTab / GM_saveTab / GM_getTabs)
    fun getTab(scriptId: String, tabId: String): String =
        tabData[scriptId]?.get(tabId) ?: "{}"

    fun saveTab(scriptId: String, tabId: String, dataJson: String) {
        tabData.getOrPut(scriptId) { ConcurrentHashMap() }[tabId] = dataJson
    }

    fun getTabs(scriptId: String): Map<String, String> =
        tabData[scriptId]?.toMap().orEmpty()

    private class CopyOnWriteListenerMap {
        private data class Entry(
            val key: String,
            val listenerId: String,
            val callback: (String, String?, String?) -> Unit,
        )

        private val byScript = ConcurrentHashMap<String, MutableList<Entry>>()

        fun add(scriptId: String, key: String, listenerId: String, callback: (String, String?, String?) -> Unit) {
            val list = byScript.getOrPut(scriptId) { mutableListOf() }
            synchronized(list) {
                list.removeAll { it.listenerId == listenerId }
                list.add(Entry(key, listenerId, callback))
            }
        }

        fun remove(scriptId: String, listenerId: String) {
            val list = byScript[scriptId] ?: return
            synchronized(list) { list.removeAll { it.listenerId == listenerId } }
        }

        fun notify(scriptId: String, key: String, oldValue: String?, newValue: String?) {
            val list = byScript[scriptId] ?: return
            val snapshot = synchronized(list) { list.filter { it.key == key } }
            snapshot.forEach { it.callback(key, oldValue, newValue) }
        }
    }
}
