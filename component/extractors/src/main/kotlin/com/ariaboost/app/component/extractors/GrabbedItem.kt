package com.ariaboost.app.component.extractors

import kotlinx.serialization.Serializable

@Serializable
enum class GrabbedItemType(val label: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGE("Image"),
    DOCUMENT("Document"),
    ARCHIVE("Archive"),
    APP("App"),
    STREAM("Stream"),
    PAGE("Page"),
    OTHER("Other"),
}

@Serializable
enum class GrabberSortField(val label: String) {
    DETECTED("Detected"),
    NAME("Name"),
    SIZE("Size"),
    TYPE("File type"),
}

@Serializable
data class GrabbedItem(
    val id: String,
    val url: String,
    val fileName: String,
    val extension: String,
    val type: GrabbedItemType,
    val sizeBytes: Long = -1L,
    val durationMs: Long = -1L,
    val mimeType: String = "",
    val referrer: String = "",
    val detectedAtMs: Long = System.currentTimeMillis(),
    val depth: Int = 0,
    val selected: Boolean = true,
    val sourceTag: String = "",
    val thumbnailUrl: String = "",
    val alreadyInQueue: Boolean = false,
    val alreadyOnDisk: Boolean = false,
    val cloudProvider: String? = null,
)

data class GrabberFilter(
    val query: String = "",
    val types: Set<GrabbedItemType> = emptySet(),
    val extensions: Set<String> = emptySet(),
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val minDurationMs: Long? = null,
    val maxDurationMs: Long? = null,
    val hideExistingUrls: Boolean = false,
    val hideExistingFiles: Boolean = false,
    val sortField: GrabberSortField = GrabberSortField.DETECTED,
    val sortAscending: Boolean = false,
)

data class CrawlConfig(
    val startUrl: String,
    val maxDepth: Int = 1,
    val threadCount: Int = 4,
    val skipExistingUrls: Boolean = false,
    val skipExistingFiles: Boolean = false,
    val probeMetadata: Boolean = true,
    val sameDomainOnly: Boolean = true,
    val maxPages: Int = 150,
    val maxItems: Int = 2000,
    val userAgent: String = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
    val cookie: String = "",
    val referer: String = "",
    val headers: Map<String, String> = emptyMap(),
)

data class CrawlProgress(
    val visitedPages: Int = 0,
    val queuedPages: Int = 0,
    val itemsFound: Int = 0,
    val activeUrl: String = "",
    val running: Boolean = false,
)

interface CloudLinkExpander {
    fun canHandle(url: String): Boolean
    suspend fun expand(url: String): List<GrabbedItem>
}
