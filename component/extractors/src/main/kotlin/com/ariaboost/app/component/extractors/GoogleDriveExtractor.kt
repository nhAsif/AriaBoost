package com.ariaboost.app.component.extractors

import com.ariaboost.app.common.utils.DownloadUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLDecoder
import java.util.UUID

sealed interface CloudExtractResult {
    data class SingleFile(val item: CloudFileEntry) : CloudExtractResult
    data class Folder(
        val provider: String,
        val folderId: String,
        val folderName: String,
        val items: List<CloudFileEntry>,
        val zipDownloadUrl: String? = null,
    ) : CloudExtractResult

    data class AuthExpired(val provider: String, val message: String) : CloudExtractResult
    data class DownloadDisabled(val provider: String, val message: String) : CloudExtractResult
    data class Error(val provider: String, val message: String) : CloudExtractResult
}

data class CloudFileEntry(
    val id: String,
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long = -1L,
    val mimeType: String = "",
    val isFolder: Boolean = false,
    val provider: String,
    val decryptionKeyBase64: String? = null,
    val decryptionIvBase64: String? = null,
    val headers: Map<String, String> = emptyMap(),
)

enum class CloudFolderSort {
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    SIZE_ASC,
}

class GoogleDriveExtractor(
    private val client: OkHttpClient = WebsiteCrawler.defaultClient(),
    private val tokenProvider: () -> String = { "" },
) : CloudLinkExpander {
    private val json = Json { ignoreUnknownKeys = true }

    override fun canHandle(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return host == "drive.google.com" || host == "docs.google.com" || host == "drive.usercontent.google.com"
    }

    override suspend fun expand(url: String): List<GrabbedItem> {
        return when (val result = extract(url)) {
            is CloudExtractResult.SingleFile -> listOf(result.item.toGrabbedItem(url))
            is CloudExtractResult.Folder -> result.items.filterNot { it.isFolder }.map { it.toGrabbedItem(url) }
            else -> emptyList()
        }
    }

    suspend fun extract(url: String): CloudExtractResult = withContext(Dispatchers.IO) {
        val parsed = parseDriveUrl(url)
            ?: return@withContext CloudExtractResult.Error(PROVIDER, "Not a recognized Google Drive URL.")
        val token = tokenProvider().trim()
        if (parsed.isFolder) {
            fetchFolder(parsed.id, token)
        } else {
            fetchFile(parsed.id, token)
        }
    }

    private fun fetchFile(fileId: String, token: String): CloudExtractResult {
        if (token.isNotEmpty()) {
            val apiUrl = "https://www.googleapis.com/drive/v3/files/$fileId?fields=id,name,size,mimeType,capabilities(canDownload)"
            val request = Request.Builder()
                .url(apiUrl)
                .header("Authorization", "Bearer $token")
                .build()
            runCatching {
                client.newCall(request).execute().use { response ->
                    when (response.code) {
                        401 -> return CloudExtractResult.AuthExpired(
                            PROVIDER,
                            "Google Drive session expired. Please sign in again.",
                        )
                        403 -> return CloudExtractResult.DownloadDisabled(
                            PROVIDER,
                            "Access denied or owner disabled downloads for this file.",
                        )
                    }
                    if (response.isSuccessful) {
                        val body = response.body.string()
                        return parseFileMetadataJson(body, fileId, token)
                    }
                }
            }
        }

        val downloadPageUrl = "https://drive.google.com/uc?export=download&id=$fileId"
        return runCatching {
            client.newCall(Request.Builder().url(downloadPageUrl).build()).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty()
                if (!contentType.contains("html", ignoreCase = true)) {
                    val fileName = parseDispositionFilename(response.header("Content-Disposition"))
                        .ifBlank { "drive_$fileId" }
                    val size = response.header("Content-Length")?.toLongOrNull() ?: -1L
                    return CloudExtractResult.SingleFile(
                        CloudFileEntry(
                            id = fileId,
                            name = fileName,
                            downloadUrl = downloadPageUrl,
                            sizeBytes = size,
                            mimeType = contentType,
                            provider = PROVIDER,
                        ),
                    )
                }
                val html = response.body.string()
                parseConfirmPageHtml(html, fileId)
            }
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Failed to inspect Google Drive file: ${it.message ?: "network error"}")
        }
    }

    private fun fetchFolder(folderId: String, token: String): CloudExtractResult {
        if (token.isEmpty()) {
            return CloudExtractResult.AuthExpired(
                PROVIDER,
                "Sign in to Google Drive to browse and download shared folders.",
            )
        }
        val query = "'$folderId'+in+parents+and+trashed=false"
        val apiUrl = "https://www.googleapis.com/drive/v3/files?q=$query&pageSize=200&fields=files(id,name,size,mimeType)"
        val request = Request.Builder()
            .url(apiUrl)
            .header("Authorization", "Bearer $token")
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    401 -> return CloudExtractResult.AuthExpired(
                        PROVIDER,
                        "Google Drive session expired. Please sign in again.",
                    )
                    403 -> return CloudExtractResult.DownloadDisabled(
                        PROVIDER,
                        "You do not have permission to list this Google Drive folder.",
                    )
                }
                if (!response.isSuccessful) {
                    return CloudExtractResult.Error(PROVIDER, "Google Drive returned HTTP ${response.code}.")
                }
                parseFolderListJson(response.body.string(), folderId, token)
            }
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Failed to list Google Drive folder: ${it.message ?: "network error"}")
        }
    }

    fun parseFileMetadataJson(jsonBody: String, fileId: String, token: String = ""): CloudExtractResult {
        return runCatching {
            val obj = json.parseToJsonElement(jsonBody).jsonObject
            val canDownload = obj["capabilities"]?.jsonObject?.get("canDownload")?.jsonPrimitive?.content?.toBooleanStrictOrNull()
            if (canDownload == false) {
                return CloudExtractResult.DownloadDisabled(
                    PROVIDER,
                    "The file owner has disabled downloads for this Google Drive item.",
                )
            }
            val name = obj["name"]?.jsonPrimitive?.content?.let { DownloadUtils.sanitizeFilename(it, "drive_$fileId") }
                ?: "drive_$fileId"
            val size = obj["size"]?.jsonPrimitive?.content?.toLongOrNull() ?: -1L
            val mime = obj["mimeType"]?.jsonPrimitive?.content.orEmpty()
            val url = if (token.isNotEmpty()) {
                "https://www.googleapis.com/drive/v3/files/$fileId?alt=media"
            } else {
                "https://drive.google.com/uc?export=download&id=$fileId"
            }
            val headers = if (token.isNotEmpty()) mapOf("Authorization" to "Bearer $token") else emptyMap()
            CloudExtractResult.SingleFile(
                CloudFileEntry(
                    id = fileId,
                    name = name,
                    downloadUrl = url,
                    sizeBytes = size,
                    mimeType = mime,
                    provider = PROVIDER,
                    headers = headers,
                ),
            )
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Could not parse Google Drive file metadata.")
        }
    }

    fun parseFolderListJson(jsonBody: String, folderId: String, token: String = ""): CloudExtractResult {
        return runCatching {
            val root = json.parseToJsonElement(jsonBody).jsonObject
            val errorObj = root["error"]?.jsonObject
            if (errorObj != null) {
                val code = errorObj["code"]?.jsonPrimitive?.content?.toIntOrNull()
                val msg = errorObj["message"]?.jsonPrimitive?.content ?: "Google Drive error"
                return if (code == 401) {
                    CloudExtractResult.AuthExpired(PROVIDER, "Google Drive session expired: $msg")
                } else {
                    CloudExtractResult.Error(PROVIDER, msg)
                }
            }
            val files = root["files"]?.jsonArray.orEmpty().mapNotNull { el ->
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.content?.let { DownloadUtils.sanitizeFilename(it, id) } ?: id
                val mime = obj["mimeType"]?.jsonPrimitive?.content.orEmpty()
                val isFolder = mime == "application/vnd.google-apps.folder"
                val size = obj["size"]?.jsonPrimitive?.content?.toLongOrNull() ?: -1L
                val url = if (token.isNotEmpty()) {
                    "https://www.googleapis.com/drive/v3/files/$id?alt=media"
                } else {
                    "https://drive.google.com/uc?export=download&id=$id"
                }
                val headers = if (token.isNotEmpty()) mapOf("Authorization" to "Bearer $token") else emptyMap()
                CloudFileEntry(
                    id = id,
                    name = name,
                    downloadUrl = url,
                    sizeBytes = size,
                    mimeType = mime,
                    isFolder = isFolder,
                    provider = PROVIDER,
                    headers = headers,
                )
            }
            CloudExtractResult.Folder(
                provider = PROVIDER,
                folderId = folderId,
                folderName = "Drive Folder ($folderId)",
                items = files,
            )
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Could not parse Google Drive folder listing.")
        }
    }

    fun parseConfirmPageHtml(html: String, fileId: String): CloudExtractResult {
        val lower = html.lowercase()
        if (lower.contains("sorry, the owner hasn't given you permission") ||
            lower.contains("you can't view or download this file") ||
            lower.contains("download quota exceeded") ||
            lower.contains("downloads have been disabled")
        ) {
            return CloudExtractResult.DownloadDisabled(
                PROVIDER,
                "Google Drive blocked downloading this file (disabled by owner or quota exceeded).",
            )
        }
        val confirmToken = confirmTokenRegex.find(html)?.groupValues?.getOrNull(1)
            ?: hiddenConfirmRegex.find(html)?.groupValues?.getOrNull(1)
            ?: "t"
        val uuid = hiddenUuidRegex.find(html)?.groupValues?.getOrNull(1)
        val fileName = ucNameRegex.find(html)?.groupValues?.getOrNull(1)
            ?.let { DownloadUtils.sanitizeFilename(it, "drive_$fileId") }
            ?: "drive_$fileId"
        val confirmUrl = buildString {
            append("https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=$confirmToken")
            if (!uuid.isNullOrBlank()) append("&uuid=$uuid")
        }
        return CloudExtractResult.SingleFile(
            CloudFileEntry(
                id = fileId,
                name = fileName,
                downloadUrl = confirmUrl,
                provider = PROVIDER,
            ),
        )
    }

    private fun parseDispositionFilename(header: String?): String {
        if (header.isNullOrBlank()) return ""
        val match = Regex("""filename\*?=(?:UTF-8'')?["']?([^"';]+)["']?""", RegexOption.IGNORE_CASE).find(header)
        val raw = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return if (raw.isEmpty()) "" else DownloadUtils.sanitizeFilename(
            runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw),
            "",
        )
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

    data class ParsedDriveUrl(val id: String, val isFolder: Boolean)

    companion object {
        const val PROVIDER = "gdrive"

        private val filePathRegex = Regex("""/file/d/([A-Za-z0-9_-]{10,})""")
        private val folderPathRegex = Regex("""/(?:drive/(?:u/\d+/)?)?folders/([A-Za-z0-9_-]{10,})""")
        private val queryIdRegex = Regex("""[?&]id=([A-Za-z0-9_-]{10,})""")
        private val confirmTokenRegex = Regex("""confirm=([0-9A-Za-z_-]+)""")
        private val hiddenConfirmRegex = Regex("""name=["']confirm["']\s+value=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val hiddenUuidRegex = Regex("""name=["']uuid["']\s+value=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val ucNameRegex = Regex("""class=["']uc-name-size["'][^>]*>\s*<a[^>]*>([^<]+)</a>""", RegexOption.IGNORE_CASE)

        fun parseDriveUrl(url: String): ParsedDriveUrl? {
            folderPathRegex.find(url)?.groupValues?.getOrNull(1)?.let {
                return ParsedDriveUrl(it, isFolder = true)
            }
            filePathRegex.find(url)?.groupValues?.getOrNull(1)?.let {
                return ParsedDriveUrl(it, isFolder = false)
            }
            queryIdRegex.find(url)?.groupValues?.getOrNull(1)?.let {
                val isFolder = url.contains("folder", ignoreCase = true)
                return ParsedDriveUrl(it, isFolder = isFolder)
            }
            return null
        }
    }
}
