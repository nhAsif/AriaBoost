package com.ariaboost.app.component.browser

import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Clean interceptor contract so Phase 8 (media sniffer), Phase 10 (ad blocker & userscripts),
 * and Phase 11 (password manager, WebRTC guard, translator) plug in without rewriting the browser.
 */
interface BrowserRequestInterceptor {
    fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? = null
    fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = false
    fun onPageStarted(view: WebView, url: String) {}
    fun onPageFinished(view: WebView, url: String) {}
}

/**
 * Registry for JavaScript snippets injected at document start/end (Phase 10 userscripts,
 * Phase 11 password manager / translator, Phase 6 text selection & mute helpers).
 */
class BrowserJsInjector {
    private val documentStartScripts = mutableListOf<String>()
    private val documentEndScripts = mutableListOf<String>()

    fun registerDocumentStart(script: String) {
        if (script.isNotBlank() && script !in documentStartScripts) {
            documentStartScripts += script
        }
    }

    fun registerDocumentEnd(script: String) {
        if (script.isNotBlank() && script !in documentEndScripts) {
            documentEndScripts += script
        }
    }

    fun clear() {
        documentStartScripts.clear()
        documentEndScripts.clear()
    }

    fun injectDocumentEnd(webView: WebView) {
        documentEndScripts.forEach { script ->
            webView.evaluateJavascript(script, null)
        }
    }

    companion object {
        const val FORCE_TEXT_SELECTION_JS = """
            (function() {
                var css = '* { -webkit-user-select: text !important; user-select: text !important; }';
                var style = document.getElementById('__ariaboost_force_select');
                if (!style) {
                    style = document.createElement('style');
                    style.id = '__ariaboost_force_select';
                    style.textContent = css;
                    (document.head || document.documentElement).appendChild(style);
                }
                document.oncontextmenu = null;
                document.onselectstart = null;
                document.oncopy = null;
            })();
        """

        fun muteMediaJs(muted: Boolean): String = """
            (function() {
                var muted = $muted;
                document.querySelectorAll('video, audio').forEach(function(el) {
                    el.muted = muted;
                });
            })();
        """

        const val COUNT_WEB_WORKERS_JS = """
            (function() {
                if (typeof window.__ariaboostWorkerCount === 'number') {
                    return window.__ariaboostWorkerCount;
                }
                return 0;
            })();
        """

        const val WORKER_MONITOR_INIT_JS = """
            (function() {
                if (window.__ariaboostWorkerPatched) return;
                window.__ariaboostWorkerPatched = true;
                window.__ariaboostWorkerCount = 0;
                var OrigWorker = window.Worker;
                if (typeof OrigWorker === 'function') {
                    window.Worker = function(scriptURL, options) {
                        window.__ariaboostWorkerCount++;
                        return new OrigWorker(scriptURL, options);
                    };
                    window.Worker.prototype = OrigWorker.prototype;
                }
            })();
        """
    }
}

class BrowserWebViewClient(
    private val interceptors: List<BrowserRequestInterceptor> = emptyList(),
    private val jsInjector: BrowserJsInjector = BrowserJsInjector(),
    private val onPageStartedCallback: (url: String) -> Unit = {},
    private val onPageFinishedCallback: (url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit = { _, _, _, _ -> },
    private val onExternalSchemeCallback: (url: String) -> Boolean = { false },
    private val onWorkerCountCallback: (Int) -> Unit = {},
    private val forceSelectionEnabled: () -> Boolean = { false },
    private val isTabMuted: () -> Boolean = { false },
    private val monitorWorkers: () -> Boolean = { true },
) : WebViewClient() {

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        for (interceptor in interceptors) {
            interceptor.shouldInterceptRequest(view, request)?.let { return it }
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url?.toString().orEmpty()
        for (interceptor in interceptors) {
            if (interceptor.shouldOverrideUrlLoading(view, request)) return true
        }
        if (url.isNotBlank() && !UrlFormatter.isHttpOrHttps(url) && !url.startsWith("about:")) {
            if (onExternalSchemeCallback(url)) return true
        }
        return false
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val safeUrl = url.orEmpty()
        if (monitorWorkers()) {
            view.evaluateJavascript(BrowserJsInjector.WORKER_MONITOR_INIT_JS, null)
        }
        interceptors.forEach { it.onPageStarted(view, safeUrl) }
        onPageStartedCallback(safeUrl)
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        val safeUrl = url.orEmpty()
        if (forceSelectionEnabled()) {
            view.evaluateJavascript(BrowserJsInjector.FORCE_TEXT_SELECTION_JS, null)
        }
        if (isTabMuted()) {
            view.evaluateJavascript(BrowserJsInjector.muteMediaJs(true), null)
        }
        if (monitorWorkers()) {
            view.evaluateJavascript(BrowserJsInjector.COUNT_WEB_WORKERS_JS) { raw ->
                raw?.trim()?.toIntOrNull()?.let(onWorkerCountCallback)
            }
        }
        jsInjector.injectDocumentEnd(view)
        interceptors.forEach { it.onPageFinished(view, safeUrl) }
        onPageFinishedCallback(
            safeUrl,
            view.title.orEmpty(),
            view.canGoBack(),
            view.canGoForward(),
        )
    }
}
