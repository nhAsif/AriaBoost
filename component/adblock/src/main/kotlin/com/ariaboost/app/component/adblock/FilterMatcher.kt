package com.ariaboost.app.component.adblock

/**
 * Matches URLs against a [CompiledFilterIndex] with microsecond average latency.
 * Precedence:
 *  1. Site whitelist
 *  2. High-priority / $important exceptions (`@@...$important` or high-priority manual allow)
 *  3. High-priority / $important blocks
 *  4. Normal exception (`@@`) rules
 *  5. Normal network block rules
 *  6. Hosts rules (suffix match, unless domain is in hosts whitelist)
 */
class FilterMatcher(
    @Volatile var index: CompiledFilterIndex = CompiledFilterIndex.empty(),
    @Volatile var websiteWhitelist: Set<String> = emptySet(),
    @Volatile var hostsWhitelist: Set<String> = emptySet(),
    @Volatile var enabled: Boolean = true,
) {
    fun match(
        url: String,
        pageUrl: String = "",
        resourceType: FilterResourceType = FilterResourceType.UNKNOWN,
    ): MatchResult {
        if (!enabled || url.isBlank()) return MatchResult.NONE
        val lowerUrl = url.lowercase()
        val requestHost = AdblockDomainUtils.extractHost(lowerUrl)
        if (requestHost.isEmpty()) return MatchResult.NONE

        val pageHost = AdblockDomainUtils.extractHost(pageUrl)
        val isThirdParty = pageHost.isNotEmpty() && !AdblockDomainUtils.isSameParty(requestHost, pageHost)

        // 1. Website whitelist
        if (isWhitelisted(pageHost, websiteWhitelist)) {
            return MatchResult(
                action = MatchAction.WHITELISTED,
                sourceName = "Website Whitelist",
                rawRule = pageHost,
            )
        }

        val idx = index

        // 2. High-priority / $important exceptions
        idx.importantAllowRules.forEach { rule ->
            if (matchesRule(rule, lowerUrl, requestHost, pageHost, isThirdParty, resourceType)) {
                return MatchResult(
                    action = MatchAction.ALLOW,
                    sourceName = idx.sourceName(rule.sourceIndex),
                    rawRule = idx.rawRule(rule.rawLineIndex),
                    isHighPriority = true,
                )
            }
        }

        // 3. High-priority / $important blocks
        idx.importantBlockRules.forEach { rule ->
            if (matchesRule(rule, lowerUrl, requestHost, pageHost, isThirdParty, resourceType)) {
                val action = if (rule.redirectResource != null) MatchAction.REDIRECT else MatchAction.BLOCK
                return MatchResult(
                    action = action,
                    redirectResource = rule.redirectResource,
                    sourceName = idx.sourceName(rule.sourceIndex),
                    rawRule = idx.rawRule(rule.rawLineIndex),
                    isHighPriority = true,
                )
            }
        }

        // 4. Normal exceptions (`@@`) — domain anchor, token, fallback
        val urlTokens = lazy(LazyThreadSafetyMode.NONE) { FilterCompiler.extractUrlTokens(lowerUrl) }

        findMatchingInDomainMap(idx.domainAllowRules, requestHost, lowerUrl, pageHost, isThirdParty, resourceType)?.let { rule ->
            return MatchResult(
                action = MatchAction.ALLOW,
                sourceName = idx.sourceName(rule.sourceIndex),
                rawRule = idx.rawRule(rule.rawLineIndex),
            )
        }
        if (idx.tokenAllowRules.isNotEmpty()) {
            urlTokens.value.forEach { tok ->
                idx.tokenAllowRules[tok]?.forEach { rule ->
                    if (matchesRule(rule, lowerUrl, requestHost, pageHost, isThirdParty, resourceType)) {
                        return MatchResult(
                            action = MatchAction.ALLOW,
                            sourceName = idx.sourceName(rule.sourceIndex),
                            rawRule = idx.rawRule(rule.rawLineIndex),
                        )
                    }
                }
            }
        }
        idx.fallbackAllowRules.forEach { rule ->
            if (matchesRule(rule, lowerUrl, requestHost, pageHost, isThirdParty, resourceType)) {
                return MatchResult(
                    action = MatchAction.ALLOW,
                    sourceName = idx.sourceName(rule.sourceIndex),
                    rawRule = idx.rawRule(rule.rawLineIndex),
                )
            }
        }

        // 5. Normal network blocks — domain anchor, token, fallback
        findMatchingInDomainMap(idx.domainBlockRules, requestHost, lowerUrl, pageHost, isThirdParty, resourceType)?.let { rule ->
            val action = if (rule.redirectResource != null) MatchAction.REDIRECT else MatchAction.BLOCK
            return MatchResult(
                action = action,
                redirectResource = rule.redirectResource,
                sourceName = idx.sourceName(rule.sourceIndex),
                rawRule = idx.rawRule(rule.rawLineIndex),
            )
        }
        if (idx.tokenBlockRules.isNotEmpty()) {
            urlTokens.value.forEach { tok ->
                idx.tokenBlockRules[tok]?.forEach { rule ->
                    if (matchesRule(rule, lowerUrl, requestHost, pageHost, isThirdParty, resourceType)) {
                        val action = if (rule.redirectResource != null) MatchAction.REDIRECT else MatchAction.BLOCK
                        return MatchResult(
                            action = action,
                            redirectResource = rule.redirectResource,
                            sourceName = idx.sourceName(rule.sourceIndex),
                            rawRule = idx.rawRule(rule.rawLineIndex),
                        )
                    }
                }
            }
        }
        idx.fallbackBlockRules.forEach { rule ->
            if (matchesRule(rule, lowerUrl, requestHost, pageHost, isThirdParty, resourceType)) {
                val action = if (rule.redirectResource != null) MatchAction.REDIRECT else MatchAction.BLOCK
                return MatchResult(
                    action = action,
                    redirectResource = rule.redirectResource,
                    sourceName = idx.sourceName(rule.sourceIndex),
                    rawRule = idx.rawRule(rule.rawLineIndex),
                )
            }
        }

        // 6. Hosts engine (skip if page or request host is in hosts whitelist)
        if (idx.hostsSet.isNotEmpty() && !isWhitelisted(pageHost, hostsWhitelist) && !isWhitelisted(requestHost, hostsWhitelist)) {
            var matchedHostsDomain: String? = null
            AdblockDomainUtils.forEachParentDomain(requestHost) { candidate ->
                if (matchedHostsDomain == null && candidate in idx.hostsSet) {
                    matchedHostsDomain = candidate
                }
            }
            if (matchedHostsDomain != null) {
                val srcIdx = idx.hostsSourceByDomain[matchedHostsDomain] ?: 0
                return MatchResult(
                    action = MatchAction.BLOCK,
                    sourceName = idx.sourceName(srcIdx),
                    rawRule = "0.0.0.0 $matchedHostsDomain",
                    isHostsRule = true,
                )
            }
        }

        return MatchResult.NONE
    }

    private fun isWhitelisted(host: String, whitelist: Set<String>): Boolean {
        if (host.isEmpty() || whitelist.isEmpty()) return false
        var hit = false
        AdblockDomainUtils.forEachParentDomain(host) { candidate ->
            if (!hit && candidate in whitelist) hit = true
        }
        return hit
    }

    private fun findMatchingInDomainMap(
        map: HashMap<String, MutableList<NetworkRule>>,
        requestHost: String,
        lowerUrl: String,
        pageHost: String,
        isThirdParty: Boolean,
        resourceType: FilterResourceType,
    ): NetworkRule? {
        if (map.isEmpty()) return null
        var matched: NetworkRule? = null
        AdblockDomainUtils.forEachParentDomain(requestHost) { candidate ->
            if (matched != null) return@forEachParentDomain
            val bucket = map[candidate] ?: return@forEachParentDomain
            for (rule in bucket) {
                if (matchesRule(rule, lowerUrl, requestHost, pageHost, isThirdParty, resourceType)) {
                    matched = rule
                    return@forEachParentDomain
                }
            }
        }
        return matched
    }

    private fun matchesRule(
        rule: NetworkRule,
        lowerUrl: String,
        requestHost: String,
        pageHost: String,
        isThirdParty: Boolean,
        resourceType: FilterResourceType,
    ): Boolean {
        if (rule.thirdPartyOnly && !isThirdParty) return false
        if (rule.firstPartyOnly && isThirdParty) return false

        if (rule.typeMask != 0 && (rule.typeMask and resourceType.bit) == 0) return false
        if (rule.invertedTypeMask != 0 && (rule.invertedTypeMask and resourceType.bit) != 0) return false

        if (rule.includeDomains.isNotEmpty()) {
            if (pageHost.isEmpty()) return false
            if (rule.includeDomains.none { AdblockDomainUtils.domainMatches(pageHost, it) }) return false
        }
        if (rule.excludeDomains.isNotEmpty() && pageHost.isNotEmpty()) {
            if (rule.excludeDomains.any { AdblockDomainUtils.domainMatches(pageHost, it) }) return false
        }

        return if (rule.isDomainAnchor) {
            matchDomainAnchor(rule.pattern, lowerUrl, requestHost, rule.isRightAnchor)
        } else if (rule.isLeftAnchor) {
            matchPatternAt(rule.pattern, lowerUrl, 0, rule.isRightAnchor)
        } else {
            matchPatternAnywhere(rule.pattern, lowerUrl, rule.isRightAnchor)
        }
    }

    private fun matchDomainAnchor(
        pattern: String,
        lowerUrl: String,
        requestHost: String,
        rightAnchor: Boolean,
    ): Boolean {
        val schemeEnd = lowerUrl.indexOf("://")
        val authorityStart = if (schemeEnd >= 0) schemeEnd + 3 else 0
        val hostIdx = lowerUrl.indexOf(requestHost, authorityStart)
        if (hostIdx < 0) return false

        var pos = hostIdx
        while (true) {
            if (matchPatternAt(pattern, lowerUrl, pos, rightAnchor)) return true
            val dot = lowerUrl.indexOf('.', pos)
            val slash = lowerUrl.indexOf('/', pos)
            if (dot < 0 || (slash in 0 until dot)) return false
            pos = dot + 1
        }
    }

    private fun matchPatternAnywhere(pattern: String, text: String, rightAnchor: Boolean): Boolean {
        if (!pattern.contains('*') && !pattern.contains('^')) {
            return if (rightAnchor) text.endsWith(pattern) else text.contains(pattern)
        }
        var start = 0
        while (start <= text.length) {
            if (matchPatternAt(pattern, text, start, rightAnchor)) return true
            if (start == text.length) break
            start++
        }
        return false
    }

    private fun matchPatternAt(
        pattern: String,
        text: String,
        startPos: Int,
        rightAnchor: Boolean,
    ): Boolean {
        var pi = 0
        var ti = startPos
        var starPi = -1
        var starTi = -1

        while (pi < pattern.length) {
            val pc = pattern[pi]
            when {
                pc == '*' -> {
                    starPi = pi++
                    starTi = ti
                }
                pc == '^' -> {
                    if (ti == text.length || isSeparator(text[ti])) {
                        pi++
                        if (ti < text.length) ti++
                    } else if (starPi >= 0) {
                        pi = starPi + 1
                        ti = ++starTi
                        if (ti > text.length) return false
                    } else {
                        return false
                    }
                }
                ti < text.length && text[ti] == pc -> {
                    pi++
                    ti++
                }
                starPi >= 0 && ti < text.length -> {
                    pi = starPi + 1
                    ti = ++starTi
                }
                else -> return false
            }
        }
        return !rightAnchor || ti == text.length
    }

    private fun isSeparator(c: Char): Boolean =
        !(c in 'a'..'z' || c in '0'..'9' || c == '_' || c == '-' || c == '.' || c == '%')
}
