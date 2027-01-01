package com.ariaboost.app.component.adblock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class ResourceStatusFilter(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    REDIRECTED("Redirected"),
    ALLOWED("Allowed"),
    WHITELISTED("Whitelisted"),
    COSMETIC("Cosmetic filter"),
    FIRST_PARTY("First party"),
    THIRD_PARTY("Third party"),
}

data class RecordedPageResource(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val pageUrl: String,
    val resourceType: FilterResourceType,
    val action: MatchAction,
    val isThirdParty: Boolean,
    val isCosmetic: Boolean = false,
    val sourceName: String = "",
    val rawRule: String = "",
    val redirectResource: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Toggleable in-memory recorder for Page Resources inspection.
 * When [enabled] is false, [record] returns immediately with zero allocation.
 */
class PageResourceRecorder(
    private val maxEntries: Int = 500,
) {
    @Volatile
    var enabled: Boolean = false
        set(value) {
            field = value
            if (!value) clear()
        }

    private val lock = Any()
    private val buffer = ArrayList<RecordedPageResource>()
    private val _resources = MutableStateFlow<List<RecordedPageResource>>(emptyList())
    val resources: StateFlow<List<RecordedPageResource>> = _resources.asStateFlow()

    fun record(
        url: String,
        pageUrl: String,
        resourceType: FilterResourceType,
        match: MatchResult,
        isCosmetic: Boolean = false,
    ) {
        if (!enabled) return
        val reqHost = AdblockDomainUtils.extractHost(url)
        val pageHost = AdblockDomainUtils.extractHost(pageUrl)
        val isThirdParty = pageHost.isNotEmpty() && reqHost.isNotEmpty() && !AdblockDomainUtils.isSameParty(reqHost, pageHost)
        val entry = RecordedPageResource(
            url = url,
            pageUrl = pageUrl,
            resourceType = resourceType,
            action = match.action,
            isThirdParty = isThirdParty,
            isCosmetic = isCosmetic,
            sourceName = match.sourceName,
            rawRule = match.rawRule,
            redirectResource = match.redirectResource,
        )
        synchronized(lock) {
            if (buffer.size >= maxEntries) {
                buffer.removeAt(0)
            }
            buffer.add(entry)
            _resources.value = buffer.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _resources.value = emptyList()
        }
    }

    companion object {
        fun filter(
            items: List<RecordedPageResource>,
            status: ResourceStatusFilter,
            type: FilterResourceType?,
            query: String = "",
        ): List<RecordedPageResource> {
            val q = query.trim().lowercase()
            return items.filter { item ->
                val statusOk = when (status) {
                    ResourceStatusFilter.ALL -> true
                    ResourceStatusFilter.BLOCKED -> item.action == MatchAction.BLOCK
                    ResourceStatusFilter.REDIRECTED -> item.action == MatchAction.REDIRECT
                    ResourceStatusFilter.ALLOWED -> item.action == MatchAction.ALLOW || item.action == MatchAction.NONE
                    ResourceStatusFilter.WHITELISTED -> item.action == MatchAction.WHITELISTED
                    ResourceStatusFilter.COSMETIC -> item.isCosmetic
                    ResourceStatusFilter.FIRST_PARTY -> !item.isThirdParty
                    ResourceStatusFilter.THIRD_PARTY -> item.isThirdParty
                }
                val typeOk = type == null || item.resourceType == type
                val queryOk = q.isEmpty() ||
                    item.url.lowercase().contains(q) ||
                    item.sourceName.lowercase().contains(q) ||
                    item.rawRule.lowercase().contains(q)
                statusOk && typeOk && queryOk
            }
        }
    }
}
