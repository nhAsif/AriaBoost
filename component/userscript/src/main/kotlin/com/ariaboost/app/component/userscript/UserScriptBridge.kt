package com.ariaboost.app.component.userscript

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Capability-token authenticated @JavascriptInterface for GM_* / GM.* APIs.
 * Never exposes arbitrary Kotlin reflection to webpages and enforces @connect
 * permissions plus explicit GM_cookie opt-in (disabled in Incognito).
 */
class UserScriptBridge(
    private val context: Context,
    private val repository: UserScriptRepository,
    private val isIncognito: () -> Boolean = { false },
    private val currentUrl: () -> String = { "" },
    private val currentTabId: () -> String = { "default" },
    private val onOpenInTab: (url: String, background: Boolean) -> Unit = { _, _ -> },
    private val onDownload: (url: String, fileName: String) -> Unit = { _, _ -> },
    private val onNotification: (title: String, text: String) -> Unit = { _, _ -> },
) {
    val capabilityToken: String = UUID.randomUUID().toString()

    private fun checkToken(token: String?): Boolean = token == capabilityToken

    @JavascriptInterface
    fun gmGetValue(token: String, scriptId: String, key: String, defaultJson: String?): String? {
        if (!checkToken(token)) return defaultJson
        return repository.storage.getValue(scriptId, key, defaultJson)
    }

    @JavascriptInterface
    fun gmSetValue(token: String, scriptId: String, key: String, valueJson: String) {
        if (!checkToken(token)) return
        repository.storage.setValue(scriptId, key, valueJson)
    }

    @JavascriptInterface
    fun gmDeleteValue(token: String, scriptId: String, key: String) {
        if (!checkToken(token)) return
        repository.storage.deleteValue(scriptId, key)
    }

    @JavascriptInterface
    fun gmListValues(token: String, scriptId: String): String {
        if (!checkToken(token)) return "[]"
        return JSONArray(repository.storage.listValues(scriptId)).toString()
    }

    @JavascriptInterface
    fun gmGetTab(token: String, scriptId: String): String {
        if (!checkToken(token)) return "{}"
        return repository.storage.getTab(scriptId, currentTabId())
    }

    @JavascriptInterface
    fun gmSaveTab(token: String, scriptId: String, dataJson: String) {
        if (!checkToken(token)) return
        repository.storage.saveTab(scriptId, currentTabId(), dataJson)
    }

    @JavascriptInterface
    fun gmGetTabs(token: String, scriptId: String): String {
        if (!checkToken(token)) return "{}"
        val obj = JSONObject()
        repository.storage.getTabs(scriptId).forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    @JavascriptInterface
    fun gmLog(token: String, scriptId: String, level: String, message: String) {
        if (!checkToken(token)) return
        val name = repository.scripts.value.firstOrNull { it.id == scriptId }?.metadata?.name ?: scriptId
        repository.logStore.log(scriptId, name, message, level, currentUrl())
    }

    @JavascriptInterface
    fun gmRegisterMenuCommand(token: String, scriptId: String, title: String, accessKey: String): String {
        if (!checkToken(token)) return ""
        val name = repository.scripts.value.firstOrNull { it.id == scriptId }?.metadata?.name ?: scriptId
        return repository.registerMenuCommand(scriptId, name, title, accessKey)
    }

    @JavascriptInterface
    fun gmUnregisterMenuCommand(token: String, commandId: String) {
        if (!checkToken(token)) return
        repository.unregisterMenuCommand(commandId)
    }

    @JavascriptInterface
    fun gmSetClipboard(token: String, text: String) {
        if (!checkToken(token)) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Userscript", text))
    }

    @JavascriptInterface
    fun gmNotification(token: String, title: String, text: String) {
        if (!checkToken(token)) return
        onNotification(title, text)
    }

    @JavascriptInterface
    fun gmOpenInTab(token: String, url: String, background: Boolean) {
        if (!checkToken(token)) return
        onOpenInTab(url, background)
    }

    @JavascriptInterface
    fun gmDownload(token: String, url: String, fileName: String) {
        if (!checkToken(token)) return
        onDownload(url, fileName)
    }

    @JavascriptInterface
    fun gmCheckConnectPermission(token: String, scriptId: String, targetUrl: String): Boolean {
        if (!checkToken(token)) return false
        val script = repository.scripts.value.firstOrNull { it.id == scriptId } ?: return false
        val pageHost = currentUrl().substringAfter("://", "").substringBefore('/').substringBefore(':')
        return repository.permissions.isConnectAllowed(script.metadata, scriptId, targetUrl, pageHost)
    }

    @JavascriptInterface
    fun gmGetCookie(token: String, scriptId: String, url: String): String {
        if (!checkToken(token)) return ""
        if (!repository.permissions.canUseCookieApi(scriptId, isIncognito())) return ""
        return runCatching { CookieManager.getInstance().getCookie(url).orEmpty() }.getOrDefault("")
    }

    @JavascriptInterface
    fun gmCheckPermission(token: String, scriptId: String, permission: String): String {
        if (!checkToken(token)) return "denied"
        val entry = repository.permissions.getForScript(scriptId)
        return when (permission.lowercase()) {
            "cookie", "gm_cookie" -> if (!isIncognito() && entry.cookieOptIn) "granted" else "prompt"
            else -> "granted"
        }
    }

    fun buildInjectionScript(script: InstalledUserScript, source: String): String {
        val escapedId = JSONObject.quote(script.id)
        val escapedToken = JSONObject.quote(capabilityToken)
        val escapedName = JSONObject.quote(script.metadata.name)
        val escapedVersion = JSONObject.quote(script.metadata.version)
        return """
            (function() {
                "use strict";
                var __abId = $escapedId;
                var __abTok = $escapedToken;
                var __abBridge = window.AriaBoostUserScriptBridge;
                var GM_info = {
                    scriptHandler: "AriaBoost",
                    version: "1.0.0",
                    script: {
                        name: $escapedName,
                        version: $escapedVersion
                    }
                };
                var GM_getValue = function(k, d) {
                    if (!__abBridge) return d;
                    var raw = __abBridge.gmGetValue(__abTok, __abId, String(k), d === undefined ? null : JSON.stringify(d));
                    if (raw === null || raw === undefined) return d;
                    try { return JSON.parse(raw); } catch(e) { return d; }
                };
                var GM_setValue = function(k, v) { if (__abBridge) __abBridge.gmSetValue(__abTok, __abId, String(k), JSON.stringify(v)); };
                var GM_deleteValue = function(k) { if (__abBridge) __abBridge.gmDeleteValue(__abTok, __abId, String(k)); };
                var GM_listValues = function() { if (!__abBridge) return []; try { return JSON.parse(__abBridge.gmListValues(__abTok, __abId)); } catch(e) { return []; } };
                var GM_addStyle = function(css) {
                    var s = document.createElement("style");
                    s.textContent = css;
                    (document.head || document.documentElement).appendChild(s);
                    return s;
                };
                var GM_addElement = function(parentOrTag, tagOrAttrs, maybeAttrs) {
                    var parent = (typeof parentOrTag === "string") ? (document.head || document.documentElement) : parentOrTag;
                    var tag = (typeof parentOrTag === "string") ? parentOrTag : tagOrAttrs;
                    var attrs = (typeof parentOrTag === "string") ? tagOrAttrs : maybeAttrs;
                    var el = document.createElement(tag);
                    if (attrs && typeof attrs === "object") {
                        Object.keys(attrs).forEach(function(k) {
                            if (k === "textContent") el.textContent = attrs[k];
                            else el.setAttribute(k, attrs[k]);
                        });
                    }
                    parent.appendChild(el);
                    return el;
                };
                var GM_log = function(msg) { if (__abBridge) __abBridge.gmLog(__abTok, __abId, "INFO", String(msg)); };
                var GM_setClipboard = function(text) { if (__abBridge) __abBridge.gmSetClipboard(__abTok, String(text)); };
                var GM_openInTab = function(url, opts) { if (__abBridge) __abBridge.gmOpenInTab(__abTok, String(url), !!(opts && (opts.active === false || opts === true))); };
                var GM_registerMenuCommand = function(title, fn, key) {
                    if (!__abBridge) return "";
                    window.__abMenuHandlers = window.__abMenuHandlers || {};
                    var id = __abBridge.gmRegisterMenuCommand(__abTok, __abId, String(title), key ? String(key) : "");
                    if (typeof fn === "function") window.__abMenuHandlers[id] = fn;
                    return id;
                };
                var GM_unregisterMenuCommand = function(id) { if (__abBridge) __abBridge.gmUnregisterMenuCommand(__abTok, String(id)); };
                var GM_download = function(urlOrOpts, name) {
                    if (!__abBridge) return;
                    if (typeof urlOrOpts === "string") __abBridge.gmDownload(__abTok, urlOrOpts, name || "");
                    else if (urlOrOpts && urlOrOpts.url) __abBridge.gmDownload(__abTok, urlOrOpts.url, urlOrOpts.name || "");
                };
                var GM_notification = function(textOrOpts, title) {
                    if (!__abBridge) return;
                    if (typeof textOrOpts === "string") __abBridge.gmNotification(__abTok, title || $escapedName, textOrOpts);
                    else if (textOrOpts) __abBridge.gmNotification(__abTok, textOrOpts.title || $escapedName, textOrOpts.text || "");
                };
                var GM_getTab = function(cb) {
                    var obj = {};
                    if (__abBridge) { try { obj = JSON.parse(__abBridge.gmGetTab(__abTok, __abId)); } catch(e) {} }
                    if (typeof cb === "function") cb(obj);
                    return obj;
                };
                var GM_saveTab = function(obj) { if (__abBridge) __abBridge.gmSaveTab(__abTok, __abId, JSON.stringify(obj || {})); };
                var GM_getTabs = function(cb) {
                    var obj = {};
                    if (__abBridge) { try { obj = JSON.parse(__abBridge.gmGetTabs(__abTok, __abId)); } catch(e) {} }
                    if (typeof cb === "function") cb(obj);
                    return obj;
                };
                var GM_icheckPermission = function(perm) { return __abBridge ? __abBridge.gmCheckPermission(__abTok, __abId, String(perm)) : "denied"; };
                var GM = {
                    info: GM_info,
                    getValue: function(k, d) { return Promise.resolve(GM_getValue(k, d)); },
                    setValue: function(k, v) { GM_setValue(k, v); return Promise.resolve(); },
                    deleteValue: function(k) { GM_deleteValue(k); return Promise.resolve(); },
                    listValues: function() { return Promise.resolve(GM_listValues()); },
                    addStyle: function(c) { return Promise.resolve(GM_addStyle(c)); },
                    setClipboard: function(t) { GM_setClipboard(t); return Promise.resolve(); },
                    openInTab: function(u, o) { GM_openInTab(u, o); },
                    notification: GM_notification,
                    registerMenuCommand: GM_registerMenuCommand
                };
                var unsafeWindow = window;
                try {
                    $source
                } catch (err) {
                    GM_log("Error: " + (err && err.message ? err.message : err));
                }
            })();
        """.trimIndent()
    }
}
