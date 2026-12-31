package com.ariaboost.app.component.browser

import android.content.Context
import android.os.Bundle
import android.os.Parcel
import android.webkit.WebView
import java.util.LinkedHashMap

/**
 * Bounded LRU pool of live WebView instances so restoring 50+ tabs uses minimal RAM.
 * Evicted WebViews serialize their back/forward state into [TabManager] before destruction.
 */
class WebViewPool(
    private val context: Context,
    private val maxLiveInstances: Int = 5,
    private val onStateEvicted: (tabId: String, historyBytes: ByteArray?) -> Unit = { _, _ -> },
    private val factory: (Context) -> WebView = { ctx -> WebView(ctx) },
) {
    private val pool = object : LinkedHashMap<String, WebView>(maxLiveInstances + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, WebView>?): Boolean {
            if (size <= maxLiveInstances || eldest == null) return false
            val evictedId = eldest.key
            val evictedView = eldest.value
            val bytes = saveStateBytes(evictedView)
            onStateEvicted(evictedId, bytes)
            destroyQuietly(evictedView)
            return true
        }
    }

    fun getOrCreate(
        tabId: String,
        restoreStateBytes: ByteArray? = null,
        configure: (WebView) -> Unit = {},
    ): WebView {
        pool[tabId]?.let { existing ->
            configure(existing)
            return existing
        }
        val webView = factory(context)
        configure(webView)
        if (restoreStateBytes != null && restoreStateBytes.isNotEmpty()) {
            restoreStateBytes(webView, restoreStateBytes)
        }
        pool[tabId] = webView
        return webView
    }

    fun getIfLive(tabId: String): WebView? = pool[tabId]

    fun snapshotAll(): Map<String, ByteArray?> = pool.mapValues { (_, view) -> saveStateBytes(view) }

    fun snapshotTab(tabId: String): ByteArray? = pool[tabId]?.let { saveStateBytes(it) }

    fun remove(tabId: String, destroy: Boolean = true): ByteArray? {
        val view = pool.remove(tabId) ?: return null
        val bytes = saveStateBytes(view)
        if (destroy) destroyQuietly(view)
        return bytes
    }

    fun pauseAllExcept(activeTabId: String?, pauseJsTimers: Boolean) {
        pool.forEach { (id, view) ->
            if (id != activeTabId) {
                view.onPause()
                if (pauseJsTimers) view.pauseTimers()
            } else {
                view.onResume()
                if (pauseJsTimers) view.resumeTimers()
            }
        }
    }

    fun destroyAll() {
        val copy = pool.values.toList()
        pool.clear()
        copy.forEach(::destroyQuietly)
    }

    companion object {
        fun saveStateBytes(webView: WebView): ByteArray? = runCatching {
            val bundle = Bundle()
            webView.saveState(bundle)
            val parcel = Parcel.obtain()
            try {
                parcel.writeBundle(bundle)
                parcel.marshall()
            } finally {
                parcel.recycle()
            }
        }.getOrNull()

        fun restoreStateBytes(webView: WebView, bytes: ByteArray): Boolean = runCatching {
            val parcel = Parcel.obtain()
            try {
                parcel.unmarshall(bytes, 0, bytes.size)
                parcel.setDataPosition(0)
                val bundle = parcel.readBundle(WebView::class.java.classLoader) ?: return false
                webView.restoreState(bundle) != null
            } finally {
                parcel.recycle()
            }
        }.getOrDefault(false)

        fun destroyQuietly(webView: WebView) {
            runCatching {
                webView.stopLoading()
                (webView.parent as? android.view.ViewGroup)?.removeView(webView)
                webView.destroy()
            }
        }
    }
}
