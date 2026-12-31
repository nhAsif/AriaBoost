package com.ariaboost.app.component.browser

import android.annotation.SuppressLint
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.BrowserDarkMode
import com.ariaboost.app.component.settings.BrowserRenderingMode

object WebViewConfigurator {
    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettings(
        webView: WebView,
        settings: AppSettings,
        isSystemDarkTheme: Boolean,
        isIncognito: Boolean,
        isDesktopMode: Boolean,
    ) {
        val ws = webView.settings
        ws.javaScriptEnabled = settings.browserJavaScriptEnabled
        ws.loadsImagesAutomatically = !settings.browserBlockImages
        ws.blockNetworkImage = settings.browserBlockImages
        ws.domStorageEnabled = !isIncognito
        ws.databaseEnabled = !isIncognito
        ws.setSupportZoom(true)
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.useWideViewPort = settings.browserWideViewport
        ws.loadWithOverviewMode = settings.browserOverviewMode
        ws.textZoom = settings.browserTextSizePercent.coerceIn(50, 250)
        ws.defaultTextEncodingName = settings.browserTextEncoding.ifBlank { "UTF-8" }
        ws.setSupportMultipleWindows(true)
        ws.javaScriptCanOpenWindowsAutomatically = settings.browserPopupHandling.code != 5
        ws.mediaPlaybackRequiresUserGesture = true
        ws.allowFileAccess = true
        ws.allowContentAccess = true
        ws.layoutAlgorithm = if (settings.browserTextReflow) {
            WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
        } else {
            WebSettings.LayoutAlgorithm.NORMAL
        }
        ws.cacheMode = if (isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT

        if (isDesktopMode || settings.browserRequestDesktopPersist) {
            ws.userAgentString = DESKTOP_USER_AGENT
            ws.useWideViewPort = true
            ws.loadWithOverviewMode = true
        } else {
            val customUa = settings.resolveUserAgent()
            if (customUa.isNotBlank()) {
                ws.userAgentString = customUa
            }
        }

        // Cookies
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(if (isIncognito) settings.browserIncognitoCookies else settings.browserAllowCookies)
            cm.setAcceptThirdPartyCookies(webView, settings.browserAllowCookies && !isIncognito)
        }

        // Safe Browsing (gated by WebViewFeature)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(ws, settings.browserSafeBrowsingEnabled)
        }

        // Algorithmic Darkening (gated by WebViewFeature)
        val shouldDarken = when (settings.browserDarkMode) {
            BrowserDarkMode.FOLLOW_THEME -> isSystemDarkTheme
            BrowserDarkMode.ALWAYS_ON -> true
            BrowserDarkMode.ALWAYS_OFF -> false
        }
        webView.setBackgroundColor(
            if (shouldDarken) android.graphics.Color.parseColor("#121212") else android.graphics.Color.WHITE,
        )
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(ws, shouldDarken)
            }
        }

        // Rendering mode (normal / inverted / grayscale / inverted grayscale)
        applyRenderingMode(webView, settings.browserRenderingMode)

        // Debugging toggle
        runCatching {
            WebView.setWebContentsDebuggingEnabled(settings.browserWebViewDebuggingEnabled)
        }
    }

    fun applyRenderingMode(webView: WebView, mode: BrowserRenderingMode) {
        when (mode) {
            BrowserRenderingMode.NORMAL -> {
                webView.setLayerType(View.LAYER_TYPE_NONE, null)
            }
            BrowserRenderingMode.INVERTED -> {
                val matrix = ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
                webView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
            }
            BrowserRenderingMode.GRAYSCALE -> {
                val matrix = ColorMatrix().apply { setSaturation(0f) }
                val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
                webView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
            }
            BrowserRenderingMode.INVERTED_GRAYSCALE -> {
                val invert = ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                val gray = ColorMatrix().apply { setSaturation(0f) }
                invert.postConcat(gray)
                val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(invert) }
                webView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
            }
        }
    }

    fun isMultiProfileSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    fun isDocumentStartScriptSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
}
