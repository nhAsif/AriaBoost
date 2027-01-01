package com.ariaboost.app.component.adblock

import android.content.Context
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * Serves clean-room minimal noop/redirect stub responses from assets/adblocker/
 * inside WebViewClient.shouldInterceptRequest.
 */
class RedirectResourceProvider(private val context: Context) {
    private val cache = HashMap<String, ByteArray>()

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "UTF-8", 204, "No Content", emptyMap(), ByteArrayInputStream(ByteArray(0)))

    fun resolveRedirect(resourceName: String?): WebResourceResponse? {
        if (resourceName.isNullOrBlank()) return null
        val normalized = resourceName.trim().lowercase().substringBefore(':')
        val (assetName, mime) = when (normalized) {
            "noopjs", "noop.js", "empty-js" -> "noop.js" to "application/javascript"
            "noopcss", "noop.css" -> "noop.css" to "text/css"
            "noophtml", "noop.html", "noopframe" -> "noop.html" to "text/html"
            "nooptext", "noop.txt", "empty" -> "noop.txt" to "text/plain"
            "1x1.gif", "1x1-transparent.gif" -> "1x1.gif" to "image/gif"
            "2x2.png", "2x2-transparent.png" -> "2x2.png" to "image/png"
            "3x2.png", "3x2-transparent.png" -> "3x2.png" to "image/png"
            "32x32.png", "32x32-transparent.png" -> "32x32.png" to "image/png"
            "noop-0.1s.mp3", "noopmp3-0.1s" -> "noop-0.1s.mp3" to "audio/mpeg"
            "noop-0.5s.mp3" -> "noop-0.5s.mp3" to "audio/mpeg"
            "noop-1s.mp4", "noopmp4-1s" -> "noop-1s.mp4" to "video/mp4"
            "noopvast2", "noopvast02.xml" -> "noopvast02.xml" to "text/xml"
            "noopvast3", "noopvast03.xml" -> "noopvast03.xml" to "text/xml"
            "noopvast4", "noopvast04.xml" -> "noopvast04.xml" to "text/xml"
            "noopvmap1", "noopvmap01.xml", "noop-vmap1.0.xml" -> "noopvmap01.xml" to "text/xml"
            "doubleclick_instream_ad_status.js" -> "doubleclick_instream_ad_status.js" to "application/javascript"
            "window.open-defuser.js", "window-open-defuser" -> {
                val bytes = WINDOW_OPEN_DEFUSER_JS.toByteArray(Charsets.UTF_8)
                return WebResourceResponse("application/javascript", "UTF-8", 200, "OK", emptyMap(), ByteArrayInputStream(bytes))
            }
            else -> return null
        }
        val bytes = synchronized(cache) {
            cache.getOrPut(assetName) {
                runCatching {
                    context.assets.open("adblocker/$assetName").use { it.readBytes() }
                }.getOrDefault(ByteArray(0))
            }
        }
        val headers = mapOf("Access-Control-Allow-Origin" to "*", "Cache-Control" to "public, max-age=86400")
        return WebResourceResponse(mime, "UTF-8", 200, "OK", headers, ByteArrayInputStream(bytes))
    }

    companion object {
        const val WINDOW_OPEN_DEFUSER_JS: String = """
            (function() {
                "use strict";
                var origOpen = window.open;
                window.open = function(url, name, specs) {
                    if (typeof url === "string" && url.length > 0) {
                        return null;
                    }
                    return origOpen ? origOpen.apply(this, arguments) : null;
                };
            })();
        """
    }
}
