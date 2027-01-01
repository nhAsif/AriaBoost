package com.ariaboost.app.component.adblock

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class AdblockRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    val adblockDir: File get() = File(context.filesDir, "adblock").also { it.mkdirs() }
    val listsDir: File get() = File(adblockDir, "lists").also { it.mkdirs() }
    val compiledIndexFile: File get() = File(adblockDir, "compiled_index.bin")

    private val sourcesFile: File get() = File(adblockDir, "sources.json")
    private val manualFile: File get() = File(adblockDir, "manual_filters.json")
    private val badFiltersFile: File get() = File(adblockDir, "bad_filters.json")
    private val whitelistFile: File get() = File(adblockDir, "whitelist.json")
    private val cosmeticFile: File get() = File(adblockDir, "cosmetic_rules.json")

    private val _sources = MutableStateFlow(loadSources())
    val sources: StateFlow<List<FilterListSource>> = _sources.asStateFlow()

    private val _manualFilters = MutableStateFlow(loadManualFilters())
    val manualFilters: StateFlow<List<ManualFilterEntry>> = _manualFilters.asStateFlow()

    private val _badFilters = MutableStateFlow(loadBadFilters())
    val badFilters: StateFlow<List<BadFilterEntry>> = _badFilters.asStateFlow()

    private val _whitelist = MutableStateFlow(loadWhitelist())
    val whitelist: StateFlow<List<WhitelistEntry>> = _whitelist.asStateFlow()

    private val _cosmeticRules = MutableStateFlow(loadCosmeticRules())
    val cosmeticRules: StateFlow<List<CosmeticHideRule>> = _cosmeticRules.asStateFlow()

    val matcher: FilterMatcher = FilterMatcher(
        index = CompiledFilterIndex.loadBinary(compiledIndexFile) ?: CompiledFilterIndex.empty(),
        websiteWhitelist = _whitelist.value.filterNot { it.hostsWhitelist }.map { it.domain }.toSet(),
        hostsWhitelist = _whitelist.value.filter { it.hostsWhitelist }.map { it.domain }.toSet(),
    )

    fun listFile(sourceId: String): File = File(listsDir, "${sourceId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.txt")

    fun addSource(name: String, url: String, type: FilterListType, enabled: Boolean = true): FilterListSource? {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return null
        val existing = _sources.value.firstOrNull { it.url.equals(cleanUrl, ignoreCase = true) }
        if (existing != null) return existing
        val entry = FilterListSource(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Custom Filter List" } },
            url = cleanUrl,
            type = type,
            enabled = enabled,
        )
        updateSources(_sources.value + entry)
        return entry
    }

    fun toggleSource(id: String, enabled: Boolean) {
        updateSources(_sources.value.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    fun removeSource(id: String) {
        listFile(id).delete()
        updateSources(_sources.value.filterNot { it.id == id })
    }

    fun updateSourceMetadata(id: String, ruleCount: Int, lastUpdatedMs: Long, error: String?) {
        updateSources(
            _sources.value.map {
                if (it.id == id) it.copy(ruleCount = ruleCount, lastUpdatedMs = lastUpdatedMs, lastError = error) else it
            },
        )
    }

    fun resetSourcesToDefault() {
        listsDir.listFiles()?.forEach { it.delete() }
        compiledIndexFile.delete()
        updateSources(DEFAULT_SOURCES)
        matcher.index = CompiledFilterIndex.empty()
    }

    fun clearCache() {
        listsDir.listFiles()?.forEach { it.delete() }
        compiledIndexFile.delete()
        updateSources(_sources.value.map { it.copy(ruleCount = 0, lastUpdatedMs = 0L, lastError = null) })
        matcher.index = CompiledFilterIndex.empty()
    }

    // Manual filters
    fun addManualFilter(rule: String, highPriority: Boolean = false, note: String = "") {
        val clean = rule.trim()
        if (clean.isEmpty()) return
        val entry = ManualFilterEntry(
            id = UUID.randomUUID().toString(),
            rule = clean,
            highPriority = highPriority,
            note = note,
        )
        updateManualFilters(_manualFilters.value + entry)
    }

    fun updateManualFilter(entry: ManualFilterEntry) {
        updateManualFilters(_manualFilters.value.map { if (it.id == entry.id) entry else it })
    }

    fun deleteManualFilter(id: String) {
        updateManualFilters(_manualFilters.value.filterNot { it.id == id })
    }

    fun replaceManualFiltersCombined(rawText: String, highPriority: Boolean) {
        val kept = _manualFilters.value.filter { it.highPriority != highPriority }
        val newEntries = rawText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { ManualFilterEntry(UUID.randomUUID().toString(), it, highPriority = highPriority) }
            .toList()
        updateManualFilters(kept + newEntries)
    }

    // Bad / disabled filters
    fun disableRule(rule: String, sourceName: String = "", reason: String = "Disabled by user") {
        val clean = rule.trim()
        if (clean.isEmpty() || _badFilters.value.any { it.rule == clean }) return
        updateBadFilters(
            _badFilters.value + BadFilterEntry(
                id = UUID.randomUUID().toString(),
                rule = clean,
                sourceName = sourceName,
                reason = reason,
            ),
        )
    }

    fun reEnableBadFilter(id: String) {
        updateBadFilters(_badFilters.value.filterNot { it.id == id })
    }

    fun clearBadFilters() {
        updateBadFilters(emptyList())
    }

    // Whitelist (Website & Hosts)
    fun addWhitelist(domainOrUrl: String, hostsWhitelist: Boolean = false) {
        val domain = AdblockDomainUtils.normalizeDomain(domainOrUrl)
        if (domain.isEmpty()) return
        val exists = _whitelist.value.any { it.domain == domain && it.hostsWhitelist == hostsWhitelist }
        if (exists) return
        updateWhitelist(_whitelist.value + WhitelistEntry(domain = domain, hostsWhitelist = hostsWhitelist))
    }

    fun removeWhitelist(domain: String, hostsWhitelist: Boolean) {
        updateWhitelist(_whitelist.value.filterNot { it.domain == domain && it.hostsWhitelist == hostsWhitelist })
    }

    fun clearWhitelist(hostsWhitelist: Boolean) {
        updateWhitelist(_whitelist.value.filterNot { it.hostsWhitelist == hostsWhitelist })
    }

    fun exportWhitelistTxt(hostsWhitelist: Boolean): String =
        _whitelist.value
            .filter { it.hostsWhitelist == hostsWhitelist }
            .map { it.domain }
            .sorted()
            .joinToString("\n")

    fun importWhitelistTxt(text: String, hostsWhitelist: Boolean): Int {
        val existing = _whitelist.value.filter { it.hostsWhitelist == hostsWhitelist }.map { it.domain }.toMutableSet()
        val added = mutableListOf<WhitelistEntry>()
        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { AdblockDomainUtils.normalizeDomain(it) }
            .filter { it.isNotEmpty() && existing.add(it) }
            .forEach { added += WhitelistEntry(domain = it, hostsWhitelist = hostsWhitelist) }
        if (added.isNotEmpty()) {
            updateWhitelist(_whitelist.value + added)
        }
        return added.size
    }

    // Cosmetic element hide rules
    fun addCosmeticRule(domains: List<String>, selector: String, sourceName: String = "Element Picker") {
        val cleanSel = selector.trim()
        if (cleanSel.isEmpty()) return
        val cleanDomains = domains.map { AdblockDomainUtils.normalizeDomain(it) }.filter { it.isNotEmpty() }.distinct()
        val raw = if (cleanDomains.isEmpty()) "##$cleanSel" else "${cleanDomains.joinToString(",")}##$cleanSel"
        val rule = CosmeticHideRule(
            id = UUID.randomUUID().toString(),
            domains = cleanDomains,
            selector = cleanSel,
            sourceName = sourceName,
            rawRule = raw,
        )
        updateCosmeticRules(_cosmeticRules.value + rule)
    }

    fun updateCosmeticRule(rule: CosmeticHideRule) {
        updateCosmeticRules(_cosmeticRules.value.map { if (it.id == rule.id) rule else it })
    }

    fun toggleCosmeticRule(id: String, enabled: Boolean) {
        updateCosmeticRules(_cosmeticRules.value.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    fun deleteCosmeticRule(id: String) {
        updateCosmeticRules(_cosmeticRules.value.filterNot { it.id == id })
    }

    fun exportCosmeticRulesTxt(): String =
        _cosmeticRules.value.joinToString("\n") { rule ->
            rule.rawRule.ifBlank {
                if (rule.domains.isEmpty()) "##${rule.selector}" else "${rule.domains.joinToString(",")}##${rule.selector}"
            }
        }

    fun importCosmeticRulesTxt(text: String): Int {
        var added = 0
        text.lineSequence().map { it.trim() }.filter { it.contains("##") }.forEach { line ->
            val domPart = line.substringBefore("##").trim()
            val selPart = line.substringAfter("##").trim()
            if (selPart.isEmpty()) return@forEach
            val domains = if (domPart.isEmpty()) emptyList() else domPart.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (_cosmeticRules.value.none { it.domains == domains && it.selector == selPart }) {
                addCosmeticRule(domains, selPart, sourceName = "Imported")
                added++
            }
        }
        return added
    }

    fun blockWebsiteViaHosts(urlOrDomain: String) {
        val domain = AdblockDomainUtils.normalizeDomain(urlOrDomain)
        if (domain.isEmpty()) return
        addManualFilter("||$domain^", highPriority = true, note = "Blocked website via hosts")
    }

    fun parseAbpSubscribeLink(url: String): Pair<String, String>? {
        val lower = url.lowercase()
        val isAbp = lower.startsWith("abp:subscribe") ||
            lower.contains("subscribe.adblockplus.org")
        if (!isAbp) return null
        val query = url.substringAfter('?', "")
        if (query.isEmpty()) return null
        val params = query.split('&').associate { pair ->
            val k = pair.substringBefore('=')
            val v = java.net.URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")
            k to v
        }
        val location = params["location"]?.trim().orEmpty()
        if (location.isEmpty()) return null
        val title = params["title"]?.trim().orEmpty()
            .ifBlank { location.substringAfterLast('/').substringBefore('?').ifBlank { "Subscribed List" } }
        return title to location
    }

    fun getBadFilterRuleSet(): Set<String> = _badFilters.value.map { it.rule }.toSet()

    fun applyCompiledIndex(index: CompiledFilterIndex) {
        matcher.index = index
        syncWhitelistToMatcher()
    }

    private fun syncWhitelistToMatcher() {
        matcher.websiteWhitelist = _whitelist.value.filterNot { it.hostsWhitelist }.map { it.domain }.toSet()
        matcher.hostsWhitelist = _whitelist.value.filter { it.hostsWhitelist }.map { it.domain }.toSet()
    }

    private fun updateSources(next: List<FilterListSource>) {
        _sources.value = next
        writeJson(sourcesFile, next)
    }

    private fun updateManualFilters(next: List<ManualFilterEntry>) {
        _manualFilters.value = next
        writeJson(manualFile, next)
    }

    private fun updateBadFilters(next: List<BadFilterEntry>) {
        _badFilters.value = next
        writeJson(badFiltersFile, next)
    }

    private fun updateWhitelist(next: List<WhitelistEntry>) {
        _whitelist.value = next
        syncWhitelistToMatcher()
        writeJson(whitelistFile, next)
    }

    private fun updateCosmeticRules(next: List<CosmeticHideRule>) {
        _cosmeticRules.value = next
        writeJson(cosmeticFile, next)
    }

    private inline fun <reified T> readJson(file: File, fallback: T): T =
        runCatching {
            if (!file.exists()) fallback else json.decodeFromString<T>(file.readText())
        }.getOrDefault(fallback)

    private inline fun <reified T> writeJson(file: File, value: T) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(value))
        }
    }

    private fun loadSources(): List<FilterListSource> =
        readJson(sourcesFile, DEFAULT_SOURCES).ifEmpty { DEFAULT_SOURCES }

    private fun loadManualFilters(): List<ManualFilterEntry> =
        readJson(manualFile, emptyList())

    private fun loadBadFilters(): List<BadFilterEntry> =
        readJson(badFiltersFile, emptyList())

    private fun loadWhitelist(): List<WhitelistEntry> =
        readJson(whitelistFile, emptyList())

    private fun loadCosmeticRules(): List<CosmeticHideRule> =
        readJson(cosmeticFile, emptyList())

    companion object {
        val DEFAULT_SOURCES: List<FilterListSource> = listOf(
            FilterListSource(
                id = "easylist",
                name = "EasyList",
                url = "https://easylist.to/easylist/easylist.txt",
                type = FilterListType.ADBLOCK,
                enabled = true,
                isDefault = true,
            ),
            FilterListSource(
                id = "easyprivacy",
                name = "EasyPrivacy",
                url = "https://easylist.to/easylist/easyprivacy.txt",
                type = FilterListType.ADBLOCK,
                enabled = true,
                isDefault = true,
            ),
            FilterListSource(
                id = "stevenblack-hosts",
                name = "StevenBlack Hosts",
                url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                type = FilterListType.HOSTS,
                enabled = true,
                isDefault = true,
            ),
            FilterListSource(
                id = "ublock-filters",
                name = "uBlock Filters",
                url = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/filters.txt",
                type = FilterListType.ADBLOCK,
                enabled = false,
                isDefault = true,
            ),
        )
    }
}
