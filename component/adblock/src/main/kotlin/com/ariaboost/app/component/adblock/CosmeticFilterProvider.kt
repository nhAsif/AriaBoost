package com.ariaboost.app.component.adblock

/**
 * Generates CSS hiding stylesheets and safe scriptlet injections for a given page URL.
 * Automatically skips scriptlets on Cloudflare challenge frames when enabled.
 */
object CosmeticFilterProvider {

    fun collectSelectorsForUrl(
        pageUrl: String,
        index: CompiledFilterIndex,
        manualCosmeticRules: List<CosmeticHideRule>,
        includeGenericCosmetics: Boolean = false,
        websiteWhitelist: Set<String> = emptySet(),
    ): List<String> {
        val host = AdblockDomainUtils.extractHost(pageUrl)
        if (host.isEmpty()) return emptyList()
        if (websiteWhitelist.any { AdblockDomainUtils.domainMatches(host, it) }) return emptyList()

        val exceptions = HashSet<String>()
        AdblockDomainUtils.forEachParentDomain(host) { domain ->
            index.cosmeticExceptionByDomain[domain]?.forEach { exceptions.add(it.selector) }
        }
        manualCosmeticRules
            .filter { it.enabled && it.isException }
            .filter { it.domains.isEmpty() || it.domains.any { d -> AdblockDomainUtils.domainMatches(host, d) } }
            .forEach { exceptions.add(it.selector) }

        val selectors = LinkedHashSet<String>()
        if (includeGenericCosmetics) {
            index.genericCosmeticSelectors.forEach { sel ->
                if (sel !in exceptions) selectors.add(sel)
            }
        }

        AdblockDomainUtils.forEachParentDomain(host) { domain ->
            index.cosmeticHideByDomain[domain]?.forEach { rule ->
                if (rule.enabled && rule.selector !in exceptions) selectors.add(rule.selector)
            }
        }

        manualCosmeticRules
            .filter { it.enabled && !it.isException }
            .filter { it.domains.isEmpty() || it.domains.any { d -> AdblockDomainUtils.domainMatches(host, d) } }
            .forEach { rule ->
                if (rule.selector !in exceptions) selectors.add(rule.selector)
            }

        return selectors.toList()
    }

    fun buildCssInjectionJs(selectors: List<String>): String {
        if (selectors.isEmpty()) return ""
        val css = selectors.chunked(200).joinToString("") { chunk ->
            "${chunk.joinToString(",")} { display: none !important; visibility: hidden !important; }"
        }
        val escaped = css.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "")
        return """
            (function() {
                var css = '$escaped';
                var id = '__ariaboost_cosmetic_css';
                var style = document.getElementById(id);
                if (!style) {
                    style = document.createElement('style');
                    style.id = id;
                    style.textContent = css;
                    (document.head || document.documentElement).appendChild(style);
                } else {
                    style.textContent = css;
                }
            })();
        """.trimIndent()
    }

    fun buildScriptletsForUrl(
        pageUrl: String,
        index: CompiledFilterIndex,
        skipInCloudflareFrames: Boolean = true,
    ): String {
        if (skipInCloudflareFrames && AdblockDomainUtils.isCloudflareChallengeUrl(pageUrl)) {
            return ""
        }
        val host = AdblockDomainUtils.extractHost(pageUrl)
        if (host.isEmpty()) return ""
        val matched = index.scriptletRules.filter { sr ->
            !sr.isException &&
                (sr.domains.isEmpty() || sr.domains.any { AdblockDomainUtils.domainMatches(host, it) }) &&
                sr.excludeDomains.none { AdblockDomainUtils.domainMatches(host, it) }
        }
        if (matched.isEmpty()) return ""
        return matched.joinToString("\n") { sr ->
            when (sr.name.lowercase()) {
                "window.open-defuser", "nowoif" -> RedirectResourceProvider.WINDOW_OPEN_DEFUSER_JS
                "abort-on-property-read", "aopr" -> {
                    val prop = sr.args.firstOrNull().orEmpty().replace("'", "\\'")
                    if (prop.isEmpty()) "" else """
                        (function(){try{Object.defineProperty(window,'$prop',{get:function(){throw new ReferenceError('Blocked');},configurable:true});}catch(e){}})();
                    """.trimIndent()
                }
                else -> ""
            }
        }
    }

    fun buildCosmeticRuleString(domain: String, selector: String): String {
        val cleanDom = AdblockDomainUtils.normalizeDomain(domain)
        val cleanSel = selector.trim()
        return if (cleanDom.isEmpty()) "##$cleanSel" else "$cleanDom##$cleanSel"
    }
}
