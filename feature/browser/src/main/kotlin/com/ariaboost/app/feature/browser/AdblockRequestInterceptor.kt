package com.ariaboost.app.feature.browser

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import com.ariaboost.app.component.adblock.AdblockRepository
import com.ariaboost.app.component.adblock.CosmeticFilterProvider
import com.ariaboost.app.component.adblock.FilterResourceType
import com.ariaboost.app.component.adblock.MatchAction
import com.ariaboost.app.component.adblock.PageResourceRecorder
import com.ariaboost.app.component.adblock.RedirectResourceProvider
import com.ariaboost.app.component.adblock.SiteAddonPauseManager
import com.ariaboost.app.component.browser.BrowserRequestInterceptor
import com.ariaboost.app.component.userscript.UserScriptBridge
import com.ariaboost.app.component.userscript.UserScriptMetadataParser
import com.ariaboost.app.component.userscript.UserScriptRepository
import com.ariaboost.app.component.userscript.UserScriptRunAt

/**
 * Connects :component:adblock and :component:userscript into Phase 6's BrowserWebViewClient.
 */
class AdblockRequestInterceptor(
    context: Context,
    private val adblockRepository: AdblockRepository,
    private val recorder: PageResourceRecorder,
    private val userScriptRepository: UserScriptRepository? = null,
    private val userScriptBridge: UserScriptBridge? = null,
    private val includeGenericCosmetics: () -> Boolean = { false },
    private val skipScriptletsInCloudflare: () -> Boolean = { true },
    private val onAbpSubscribeLink: (title: String, url: String) -> Unit = { _, _ -> },
    private val onUserScriptInstallUrl: (url: String) -> Unit = {},
) : BrowserRequestInterceptor {

    private val redirectProvider = RedirectResourceProvider(context)

    @Volatile
    private var currentPageUrl: String = ""

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        val url = request.url?.toString().orEmpty()
        if (url.isBlank()) return null

        val pageUrl = currentPageUrl
        if (SiteAddonPauseManager.isPaused(pageUrl)) return null

        val type = FilterResourceType.guessFromUrl(
            url = url,
            mimeHint = request.requestHeaders["Accept"],
            isMainFrame = request.isForMainFrame,
        )

        val result = adblockRepository.matcher.match(url, pageUrl, type)
        if (recorder.enabled) {
            recorder.record(url, pageUrl, type, result)
        }

        return when (result.action) {
            MatchAction.REDIRECT -> redirectProvider.resolveRedirect(result.redirectResource)
                ?: redirectProvider.emptyResponse()
            MatchAction.BLOCK -> redirectProvider.emptyResponse()
            else -> null
        }
    }

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean {
        val url = request.url?.toString().orEmpty()
        adblockRepository.parseAbpSubscribeLink(url)?.let { (title, location) ->
            onAbpSubscribeLink(title, location)
            return true
        }
        if (UserScriptMetadataParser.isUserScriptInstallUrl(url)) {
            onUserScriptInstallUrl(url)
            return true
        }
        return false
    }

    override fun onPageStarted(view: WebView, url: String) {
        currentPageUrl = url
        recorder.clear()
        userScriptRepository?.clearMenuCommandsForPage()
        if (SiteAddonPauseManager.isPaused(url)) return

        // Inject document-start scriptlets & userscripts
        val scriptlets = CosmeticFilterProvider.buildScriptletsForUrl(
            pageUrl = url,
            index = adblockRepository.matcher.index,
            skipInCloudflareFrames = skipScriptletsInCloudflare(),
        )
        if (scriptlets.isNotBlank()) {
            view.evaluateJavascript(scriptlets, null)
        }
        injectUserScripts(view, url, UserScriptRunAt.DOCUMENT_START)
    }

    override fun onPageFinished(view: WebView, url: String) {
        currentPageUrl = url
        if (SiteAddonPauseManager.isPaused(url)) return

        val selectors = CosmeticFilterProvider.collectSelectorsForUrl(
            pageUrl = url,
            index = adblockRepository.matcher.index,
            manualCosmeticRules = adblockRepository.cosmeticRules.value,
            includeGenericCosmetics = includeGenericCosmetics(),
            websiteWhitelist = adblockRepository.matcher.websiteWhitelist,
        )
        if (selectors.isNotEmpty()) {
            view.evaluateJavascript(CosmeticFilterProvider.buildCssInjectionJs(selectors), null)
        }

        injectUserScripts(view, url, UserScriptRunAt.DOCUMENT_END)
        injectUserScripts(view, url, UserScriptRunAt.DOCUMENT_IDLE)
    }

    private fun injectUserScripts(view: WebView, url: String, runAt: UserScriptRunAt) {
        val repo = userScriptRepository ?: return
        val bridge = userScriptBridge ?: return
        val scripts = repo.matchingScriptsForUrl(url, runAt)
        scripts.forEach { script ->
            val source = repo.getSource(script.id)
            if (source.isNotBlank()) {
                val wrapped = bridge.buildInjectionScript(script, source)
                view.evaluateJavascript(wrapped, null)
                repo.incrementExecutionCount(script.id)
            }
        }
    }
}
