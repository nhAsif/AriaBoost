package com.ariaboost.app.component.userscript

object UserScriptMetadataParser {
    private val BLOCK_START = Regex("^\\s*//\\s*==UserScript==\\s*$", RegexOption.IGNORE_CASE)
    private val BLOCK_END = Regex("^\\s*//\\s*==/UserScript==\\s*$", RegexOption.IGNORE_CASE)
    private val DIRECTIVE_LINE = Regex("^\\s*//\\s*@([a-zA-Z-]+)(?:\\s+(.*))?$")

    // Common raw TLDs rejected as overly broad @connect rules
    private val RAW_TLDS = setOf(
        "com", "net", "org", "edu", "gov", "io", "co", "me", "info", "biz",
        "tv", "cc", "xyz", "dev", "app", "ai", "uk", "de", "fr", "jp", "cn",
        "ru", "br", "in", "au", "ca", "nl", "es", "it", "pl", "se", "no",
        "co.uk", "org.uk", "co.jp", "com.au", "com.br", "co.in", "co.nz",
    )

    fun parse(source: String): UserScriptMetadata {
        var inBlock = false
        var name = "Unnamed Script"
        var namespace = ""
        var version = "1.0.0"
        var description = ""
        var author = ""
        val matches = mutableListOf<String>()
        val includes = mutableListOf<String>()
        val excludes = mutableListOf<String>()
        val grants = mutableListOf<String>()
        val connects = mutableListOf<String>()
        val invalidConnects = mutableListOf<String>()
        var runAt = UserScriptRunAt.DOCUMENT_IDLE
        val requires = mutableListOf<String>()
        val resources = linkedMapOf<String, String>()
        var updateUrl = ""
        var downloadUrl = ""
        var homepageUrl = ""
        var iconUrl = ""

        source.lineSequence().forEach { line ->
            if (!inBlock) {
                if (BLOCK_START.matches(line)) inBlock = true
                return@forEach
            }
            if (BLOCK_END.matches(line)) {
                inBlock = false
                return@forEach
            }
            val match = DIRECTIVE_LINE.matchEntire(line) ?: return@forEach
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].trim()
            if (value.isEmpty()) return@forEach

            when (key) {
                "name" -> name = value
                "namespace" -> namespace = value
                "version" -> version = value
                "description" -> description = value
                "author" -> author = value
                "match" -> matches += value
                "include" -> includes += value
                "exclude", "exclude-match" -> excludes += value
                "grant" -> grants += value
                "connect" -> {
                    val lower = value.lowercase()
                    if (lower == "*" || lower == "self" || lower == "localhost" || isValidConnectHost(lower)) {
                        connects += lower
                    } else {
                        invalidConnects += value
                    }
                }
                "run-at" -> runAt = UserScriptRunAt.fromDirective(value)
                "require" -> requires += value
                "resource" -> {
                    val parts = value.split(Regex("\\s+"), limit = 2)
                    if (parts.size == 2) resources[parts[0].trim()] = parts[1].trim()
                }
                "updateurl" -> updateUrl = value
                "downloadurl" -> downloadUrl = value
                "homepage", "homepageurl" -> homepageUrl = value
                "icon", "iconurl" -> iconUrl = value
            }
        }

        return UserScriptMetadata(
            name = name,
            namespace = namespace,
            version = version,
            description = description,
            author = author,
            matches = matches.distinct(),
            includes = includes.distinct(),
            excludes = excludes.distinct(),
            grants = grants.distinct(),
            connects = connects.distinct(),
            invalidConnects = invalidConnects.distinct(),
            runAt = runAt,
            requires = requires.distinct(),
            resources = resources,
            updateUrl = updateUrl,
            downloadUrl = downloadUrl,
            homepageUrl = homepageUrl,
            iconUrl = iconUrl,
        )
    }

    fun isValidConnectHost(host: String): Boolean {
        val clean = host.trim().trimEnd('.').lowercase()
        if (clean.isEmpty()) return false
        if (clean == "*" || clean == "self" || clean == "localhost") return true
        if (clean in RAW_TLDS) return false
        // Must contain at least one dot for domain/subdomain (or be an IPv4 address)
        if (!clean.contains('.')) return false
        if (clean.startsWith(".") || clean.endsWith(".")) return false
        val stripped = clean.removePrefix("*.")
        return stripped !in RAW_TLDS && stripped.contains('.')
    }

    fun isUserScriptInstallUrl(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return path.endsWith(".user.js")
    }

    fun matchesUrl(metadata: UserScriptMetadata, url: String): Boolean {
        if (url.isBlank()) return false
        if (metadata.excludes.any { matchPattern(it, url) }) return false
        if (metadata.matches.isEmpty() && metadata.includes.isEmpty()) return false
        return metadata.matches.any { matchMatchPattern(it, url) } ||
            metadata.includes.any { matchPattern(it, url) }
    }

    fun matchPattern(pattern: String, url: String): Boolean {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return false
        // Regex @include /pattern/flags
        if (trimmed.startsWith("/") && trimmed.lastIndexOf('/') > 0) {
            val lastSlash = trimmed.lastIndexOf('/')
            val body = trimmed.substring(1, lastSlash)
            val flags = trimmed.substring(lastSlash + 1)
            val options = buildSet {
                if ('i' in flags) add(RegexOption.IGNORE_CASE)
            }
            return runCatching { Regex(body, options).containsMatchIn(url) }.getOrDefault(false)
        }
        return matchWildcard(trimmed, url)
    }

    fun matchMatchPattern(pattern: String, url: String): Boolean {
        val trimmed = pattern.trim()
        if (trimmed == "<all_urls>") {
            return url.startsWith("http://", true) || url.startsWith("https://", true) || url.startsWith("file://", true)
        }
        val schemeSep = trimmed.indexOf("://")
        if (schemeSep <= 0) return matchWildcard(trimmed, url)
        val schemePat = trimmed.substring(0, schemeSep).lowercase()
        val restPat = trimmed.substring(schemeSep + 3)

        val urlSchemeSep = url.indexOf("://")
        if (urlSchemeSep <= 0) return false
        val urlScheme = url.substring(0, urlSchemeSep).lowercase()
        val urlRest = url.substring(urlSchemeSep + 3)

        val schemeOk = when (schemePat) {
            "*" -> urlScheme == "http" || urlScheme == "https"
            else -> schemePat == urlScheme
        }
        if (!schemeOk) return false

        val hostPat = restPat.substringBefore('/')
        val pathPat = "/" + restPat.substringAfter('/', "")
        val urlHost = urlRest.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':').lowercase()
        val urlPathAndQuery = "/" + urlRest.substringAfter('/', "")

        val hostOk = when {
            hostPat == "*" -> true
            hostPat.startsWith("*.") -> {
                val base = hostPat.substring(2).lowercase()
                urlHost == base || urlHost.endsWith(".$base")
            }
            else -> urlHost == hostPat.lowercase()
        }
        if (!hostOk) return false

        return matchWildcard(pathPat, urlPathAndQuery)
    }

    private fun matchWildcard(pattern: String, text: String): Boolean {
        val regex = buildString {
            append('^')
            pattern.forEach { ch ->
                when (ch) {
                    '*' -> append(".*")
                    '.', '?', '+', '^', '$', '{', '}', '(', ')', '|', '[', ']', '\\' -> {
                        append('\\')
                        append(ch)
                    }
                    else -> append(ch)
                }
            }
            append('$')
        }
        return runCatching { Regex(regex, RegexOption.IGNORE_CASE).matches(text) }.getOrDefault(false)
    }

    fun compareVersions(a: String, b: String): Int {
        val partsA = a.split('.', '-', '_').map { it.toIntOrNull() }
        val partsB = b.split('.', '-', '_').map { it.toIntOrNull() }
        val max = maxOf(partsA.size, partsB.size)
        for (i in 0 until max) {
            val pa = partsA.getOrNull(i)
            val pb = partsB.getOrNull(i)
            if (pa != null && pb != null && pa != pb) return pa.compareTo(pb)
            val sa = a.split('.', '-', '_').getOrNull(i).orEmpty()
            val sb = b.split('.', '-', '_').getOrNull(i).orEmpty()
            if (sa != sb) return sa.compareTo(sb)
        }
        return 0
    }
}
