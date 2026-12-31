package com.ariaboost.app.component.extractors

import com.ariaboost.app.common.utils.DownloadUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.UUID

class DropboxExtractor(
    private val client: OkHttpClient = WebsiteCrawler.defaultClient(),
    private val tokenProvider: () -> String = { "" },
) : CloudLinkExpander {
    private val json = Json { ignoreUnknownKeys = true }

    override fun canHandle(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return host == "www.dropbox.com" || host == "dropbox.com" || host == "dl.dropboxusercontent.com"
    }

    override suspend fun expand(url: String): List<GrabbedItem> {
        return when (val result = extract(url)) {
            is CloudExtractResult.SingleFile -> listOf(result.item.toGrabbedItem(url))
            is CloudExtractResult.Folder -> result.items.filterNot { it.isFolder }.map { it.toGrabbedItem(url) }
            else -> emptyList()
        }
    }

    suspend fun extract(url: String): CloudExtractResult = withContext(Dispatchers.IO) {
        val normalized = normalizeDirectUrl(url)
        val token = tokenProvider().trim()
        if (token.isEmpty()) {
            val isFolderHint = url.contains("/sh/") || url.contains("/scl/fo/")
            return@withContext if (isFolderHint) {
                CloudExtractResult.Folder(
                    provider = PROVIDER,
                    folderId = url,
                    folderName = "Dropbox Shared Folder",
                    items = emptyList(),
                    zipDownloadUrl = normalized,
                )
            } else {
                CloudExtractResult.SingleFile(
                    CloudFileEntry(
                        id = url,
                        name = DownloadUtils.extractFilenameFromUrl(normalized).ifBlank { "dropbox_file" },
                        downloadUrl = normalized,
                        provider = PROVIDER,
                    ),
                )
            }
        }

        val metadataPayload = buildJsonObject { put("url", url) }.toString()
        val metaRequest = Request.Builder()
            .url("https://api.dropboxapi.com/2/sharing/get_shared_link_metadata")
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(metadataPayload.toRequestBody(JSON_MEDIA))
            .build()

        runCatching {
            client.newCall(metaRequest).execute().use { response ->
                val body = response.body.string()
                if (response.code == 401) {
                    return@withContext CloudExtractResult.AuthExpired(
                        PROVIDER,
                        "Dropbox access token expired or invalid. Please update it.",
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext parseErrorResponse(body, response.code)
                }
                val parsed = parseSharedLinkMetadata(body, url)
                if (parsed is CloudExtractResult.Folder) {
                    val entries = listSharedFolder(url, token)
                    parsed.copy(items = entries, zipDownloadUrl = normalized)
                } else {
                    parsed
                }
            }
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Failed to contact Dropbox: ${it.message ?: "network error"}")
        }
    }

    private fun listSharedFolder(sharedUrl: String, token: String): List<CloudFileEntry> {
        val payload = buildJsonObject {
            put("path", "")
            put("shared_link", buildJsonObject { put("url", sharedUrl) })
        }.toString()
        val request = Request.Builder()
            .url("https://api.dropboxapi.com/2/files/list_folder")
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                parseFolderListJson(response.body.string(), sharedUrl)
            }
        }.getOrDefault(emptyList())
    }

    fun parseSharedLinkMetadata(jsonBody: String, originalUrl: String): CloudExtractResult {
        return runCatching {
            val obj = json.parseToJsonElement(jsonBody).jsonObject
            val tag = obj[".tag"]?.jsonPrimitive?.content.orEmpty()
            val id = obj["id"]?.jsonPrimitive?.content ?: originalUrl
            val name = obj["name"]?.jsonPrimitive?.content?.let { DownloadUtils.sanitizeFilename(it, "dropbox_item") }
                ?: DownloadUtils.extractFilenameFromUrl(originalUrl)
            val size = obj["size"]?.jsonPrimitive?.content?.toLongOrNull() ?: -1L
            val directUrl = normalizeDirectUrl(obj["url"]?.jsonPrimitive?.content ?: originalUrl)
            if (tag == "folder") {
                CloudExtractResult.Folder(
                    provider = PROVIDER,
                    folderId = id,
                    folderName = name,
                    items = emptyList(),
                    zipDownloadUrl = directUrl,
                )
            } else {
                CloudExtractResult.SingleFile(
                    CloudFileEntry(
                        id = id,
                        name = name,
                        downloadUrl = directUrl,
                        sizeBytes = size,
                        provider = PROVIDER,
                    ),
                )
            }
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Could not parse Dropbox metadata response.")
        }
    }

    fun parseFolderListJson(jsonBody: String, sharedUrl: String): List<CloudFileEntry> {
        return runCatching {
            val root = json.parseToJsonElement(jsonBody).jsonObject
            root["entries"]?.jsonArray.orEmpty().mapNotNull { el ->
                val obj = el.jsonObject
                val tag = obj[".tag"]?.jsonPrimitive?.content.orEmpty()
                val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.content?.let { DownloadUtils.sanitizeFilename(it, id) } ?: id
                val size = obj["size"]?.jsonPrimitive?.content?.toLongOrNull() ?: -1L
                CloudFileEntry(
                    id = id,
                    name = name,
                    downloadUrl = normalizeDirectUrl(sharedUrl),
                    sizeBytes = size,
                    isFolder = tag == "folder",
                    provider = PROVIDER,
                )
            }
        }.getOrDefault(emptyList())
    }

    fun parseErrorResponse(body: String, statusCode: Int): CloudExtractResult {
        val lower = body.lowercase()
        return when {
            lower.contains("shared_link_access_denied") || lower.contains("download_disabled") || lower.contains("restricted") -> {
                CloudExtractResult.DownloadDisabled(
                    PROVIDER,
                    "This Dropbox share is restricted or downloads are disabled by the owner.",
                )
            }
            lower.contains("expired_access_token") || lower.contains("invalid_access_token") -> {
                CloudExtractResult.AuthExpired(
                    PROVIDER,
                    "Dropbox access token expired. Please enter a new token.",
                )
            }
            else -> CloudExtractResult.Error(PROVIDER, "Dropbox returned HTTP $statusCode.")
        }
    }

    private fun CloudFileEntry.toGrabbedItem(referrer: String): GrabbedItem {
        val ext = HtmlLinkParser.extensionOf(name)
        return GrabbedItem(
            id = UUID.randomUUID().toString(),
            url = downloadUrl,
            fileName = name,
            extension = ext,
            type = HtmlLinkParser.classify(ext, mimeType),
            sizeBytes = sizeBytes,
            mimeType = mimeType,
            referrer = referrer,
            sourceTag = PROVIDER,
            cloudProvider = PROVIDER,
        )
    }

    companion object {
        const val PROVIDER = "dropbox"
        const val ZIP_WARNING_TITLE = "Dropbox folder ZIP limits"
        const val ZIP_WARNING_MESSAGE = "Dropbox ZIP downloads are limited to 250 GB and 10,000 files, and cannot be resumed if interrupted."
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun normalizeDirectUrl(url: String): String {
            val trimmed = url.trim()
            return when {
                trimmed.contains("dl=0") -> trimmed.replace("dl=0", "dl=1")
                trimmed.contains("dl=1") -> trimmed
                trimmed.contains("?") -> "$trimmed&dl=1"
                else -> "$trimmed?dl=1"
            }
        }
    }
}
