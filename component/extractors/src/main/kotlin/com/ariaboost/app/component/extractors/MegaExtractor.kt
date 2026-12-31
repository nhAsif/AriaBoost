package com.ariaboost.app.component.extractors

import com.ariaboost.app.common.utils.DownloadUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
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

sealed interface MegaParsedUrl {
    data class File(val handle: String, val keyBase64Url: String) : MegaParsedUrl
    data class Folder(val handle: String, val keyBase64Url: String) : MegaParsedUrl
}

class MegaExtractor(
    private val client: OkHttpClient = WebsiteCrawler.defaultClient(),
    private val sessionIdProvider: () -> String = { "" },
) : CloudLinkExpander {
    private val json = Json { ignoreUnknownKeys = true }

    override fun canHandle(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return host == "mega.nz" || host == "www.mega.nz" || host == "mega.co.nz"
    }

    override suspend fun expand(url: String): List<GrabbedItem> {
        return when (val result = extract(url)) {
            is CloudExtractResult.SingleFile -> listOf(result.item.toGrabbedItem(url))
            is CloudExtractResult.Folder -> result.items.filterNot { it.isFolder }.map { it.toGrabbedItem(url) }
            else -> emptyList()
        }
    }

    suspend fun extract(url: String): CloudExtractResult = withContext(Dispatchers.IO) {
        val parsed = parseMegaUrl(url)
            ?: return@withContext CloudExtractResult.Error(PROVIDER, "Invalid MEGA URL format.")
        when (parsed) {
            is MegaParsedUrl.File -> fetchFile(parsed)
            is MegaParsedUrl.Folder -> fetchFolder(parsed)
        }
    }

    private fun fetchFile(parsed: MegaParsedUrl.File): CloudExtractResult {
        val keyMaterial = MegaCrypto.parseFileKey(parsed.keyBase64Url)
            ?: return CloudExtractResult.Error(
                PROVIDER,
                "Missing or invalid MEGA file decryption key (expected 32-byte base64url key).",
            )
        val payload = buildJsonArray {
            add(
                buildJsonObject {
                    put("a", "g")
                    put("g", 1)
                    put("p", parsed.handle)
                },
            )
        }.toString()
        val apiUrl = buildApiUrl(sessionIdProvider())
        return runCatching {
            client.newCall(postJson(apiUrl, payload)).execute().use { response ->
                if (!response.isSuccessful) {
                    return CloudExtractResult.Error(PROVIDER, "MEGA API returned HTTP ${response.code}.")
                }
                parseFileApiResponse(response.body.string(), parsed.handle, keyMaterial)
            }
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Failed to contact MEGA: ${it.message ?: "network error"}")
        }
    }

    private fun fetchFolder(parsed: MegaParsedUrl.Folder): CloudExtractResult {
        val folderKey = MegaCrypto.parseFolderKey(parsed.keyBase64Url)
            ?: return CloudExtractResult.Error(
                PROVIDER,
                "Missing or invalid MEGA folder decryption key (expected 16-byte base64url key).",
            )
        val payload = buildJsonArray {
            add(
                buildJsonObject {
                    put("a", "f")
                    put("c", 1)
                    put("r", 1)
                },
            )
        }.toString()
        val apiUrl = buildApiUrl(sessionIdProvider(), folderHandle = parsed.handle)
        return runCatching {
            client.newCall(postJson(apiUrl, payload)).execute().use { response ->
                if (!response.isSuccessful) {
                    return CloudExtractResult.Error(PROVIDER, "MEGA API returned HTTP ${response.code}.")
                }
                parseFolderApiResponse(response.body.string(), parsed.handle, folderKey)
            }
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Failed to list MEGA folder: ${it.message ?: "network error"}")
        }
    }

    fun parseFileApiResponse(jsonBody: String, handle: String, keyMaterial: MegaKeyMaterial): CloudExtractResult {
        return runCatching {
            val arr = json.parseToJsonElement(jsonBody).jsonArray
            val first = arr.firstOrNull() ?: return CloudExtractResult.Error(PROVIDER, "Empty MEGA response.")
            val errorCode = first.jsonPrimitive.takeIf { it.isString.not() }?.content?.toIntOrNull()
            if (errorCode != null && errorCode < 0) {
                return mapMegaError(errorCode)
            }
            val obj = first.jsonObject
            val downloadUrl = obj["g"]?.jsonPrimitive?.content
                ?: return CloudExtractResult.Error(PROVIDER, "MEGA did not return a download URL.")
            val size = obj["s"]?.jsonPrimitive?.content?.toLongOrNull() ?: -1L
            val attrRaw = obj["at"]?.jsonPrimitive?.content.orEmpty()
            val attrJson = MegaCrypto.decryptAttributes(attrRaw, keyMaterial.aesKey)
            val fileName = attrJson?.let { parseAttrName(it) }
                ?.let { DownloadUtils.sanitizeFilename(it, "mega_$handle") }
                ?: "mega_$handle"
            CloudExtractResult.SingleFile(
                CloudFileEntry(
                    id = handle,
                    name = fileName,
                    downloadUrl = downloadUrl,
                    sizeBytes = size,
                    provider = PROVIDER,
                    decryptionKeyBase64 = keyMaterial.aesKeyBase64,
                    decryptionIvBase64 = keyMaterial.ivBase64,
                ),
            )
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Could not parse MEGA file response.")
        }
    }

    fun parseFolderApiResponse(jsonBody: String, folderHandle: String, folderKey: ByteArray): CloudExtractResult {
        return runCatching {
            val arr = json.parseToJsonElement(jsonBody).jsonArray
            val first = arr.firstOrNull() ?: return CloudExtractResult.Error(PROVIDER, "Empty MEGA folder response.")
            val rootObj = first.jsonObject
            val nodes = rootObj["f"]?.jsonArray.orEmpty()
            val entries = nodes.mapNotNull { nodeEl ->
                val node = nodeEl.jsonObject
                val handle = node["h"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val type = node["t"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                if (type != 0 && type != 1) return@mapNotNull null
                val size = node["s"]?.jsonPrimitive?.content?.toLongOrNull() ?: -1L
                val attrRaw = node["a"]?.jsonPrimitive?.content.orEmpty()
                val keySpec = node["k"]?.jsonPrimitive?.content.orEmpty()
                val encryptedNodeKey = keySpec.substringAfter(':', "").takeIf { it.isNotEmpty() }
                val nodeAesKey = encryptedNodeKey?.let { enc ->
                    runCatching {
                        val encBytes = MegaCrypto.base64UrlDecode(enc)
                        val dec = MegaCrypto.decryptAes128CbcNoPadding(encBytes, folderKey)
                        if (dec.size >= 32) {
                            ByteArray(16) { i -> (dec[i].toInt() xor dec[i + 16].toInt()).toByte() }
                        } else if (dec.size >= 16) {
                            dec.copyOfRange(0, 16)
                        } else {
                            null
                        }
                    }.getOrNull()
                }
                val decryptedAttr = nodeAesKey?.let { MegaCrypto.decryptAttributes(attrRaw, it) }
                val name = decryptedAttr?.let { parseAttrName(it) }
                    ?.let { DownloadUtils.sanitizeFilename(it, handle) }
                    ?: "node_$handle"
                CloudFileEntry(
                    id = handle,
                    name = name,
                    downloadUrl = "https://mega.nz/file/$handle",
                    sizeBytes = size,
                    isFolder = type == 1,
                    provider = PROVIDER,
                    decryptionKeyBase64 = nodeAesKey?.let { java.util.Base64.getEncoder().encodeToString(it) },
                )
            }
            CloudExtractResult.Folder(
                provider = PROVIDER,
                folderId = folderHandle,
                folderName = "MEGA Folder ($folderHandle)",
                items = entries,
            )
        }.getOrElse {
            CloudExtractResult.Error(PROVIDER, "Could not parse MEGA folder listing.")
        }
    }

    private fun parseAttrName(attrJson: String): String? =
        runCatching { json.parseToJsonElement(attrJson).jsonObject["n"]?.jsonPrimitive?.content }.getOrNull()

    private fun mapMegaError(code: Int): CloudExtractResult = when (code) {
        -9, -16 -> CloudExtractResult.DownloadDisabled(PROVIDER, "MEGA file is no longer available or blocked.")
        -15 -> CloudExtractResult.AuthExpired(PROVIDER, "MEGA session expired. Please sign in again.")
        -17 -> CloudExtractResult.DownloadDisabled(PROVIDER, "MEGA transfer quota exceeded.")
        else -> CloudExtractResult.Error(PROVIDER, "MEGA error code $code.")
    }

    private fun buildApiUrl(sessionId: String, folderHandle: String? = null): String = buildString {
        append("https://g.api.mega.co.nz/cs?id=")
        append((System.currentTimeMillis() and 0xFFFF).toInt())
        if (!folderHandle.isNullOrBlank()) append("&n=$folderHandle")
        if (sessionId.isNotBlank()) append("&sid=$sessionId")
    }

    private fun postJson(url: String, body: String): Request = Request.Builder()
        .url(url)
        .header("Content-Type", "application/json")
        .post(body.toRequestBody(JSON_MEDIA))
        .build()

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
        const val PROVIDER = "mega"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val modernFileRegex = Regex("""mega(?:\.co)?\.nz/file/([A-Za-z0-9_-]+)#([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
        private val modernFolderRegex = Regex("""mega(?:\.co)?\.nz/folder/([A-Za-z0-9_-]+)#([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
        private val legacyFileRegex = Regex("""mega(?:\.co)?\.nz/#!([A-Za-z0-9_-]+)!([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
        private val legacyFolderRegex = Regex("""mega(?:\.co)?\.nz/#F!([A-Za-z0-9_-]+)!([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

        fun parseMegaUrl(url: String): MegaParsedUrl? {
            modernFolderRegex.find(url)?.let {
                return MegaParsedUrl.Folder(it.groupValues[1], it.groupValues[2])
            }
            legacyFolderRegex.find(url)?.let {
                return MegaParsedUrl.Folder(it.groupValues[1], it.groupValues[2])
            }
            modernFileRegex.find(url)?.let {
                return MegaParsedUrl.File(it.groupValues[1], it.groupValues[2])
            }
            legacyFileRegex.find(url)?.let {
                return MegaParsedUrl.File(it.groupValues[1], it.groupValues[2])
            }
            return null
        }
    }
}
