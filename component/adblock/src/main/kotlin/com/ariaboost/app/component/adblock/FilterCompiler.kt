package com.ariaboost.app.component.adblock

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Compact compiled index optimized for low-memory, sub-millisecond matching
 * inside WebViewClient.shouldInterceptRequest.
 */
class CompiledFilterIndex(
    val sourceNames: Array<String>,
    val hostsSet: HashSet<String>,
    val hostsSourceByDomain: HashMap<String, Int>,
    val domainBlockRules: HashMap<String, MutableList<NetworkRule>>,
    val domainAllowRules: HashMap<String, MutableList<NetworkRule>>,
    val tokenBlockRules: HashMap<String, MutableList<NetworkRule>>,
    val tokenAllowRules: HashMap<String, MutableList<NetworkRule>>,
    val fallbackBlockRules: MutableList<NetworkRule>,
    val fallbackAllowRules: MutableList<NetworkRule>,
    val importantBlockRules: MutableList<NetworkRule>,
    val importantAllowRules: MutableList<NetworkRule>,
    val cosmeticHideByDomain: HashMap<String, MutableList<CosmeticHideRule>>,
    val cosmeticExceptionByDomain: HashMap<String, MutableList<CosmeticHideRule>>,
    val genericCosmeticSelectors: List<String>,
    val scriptletRules: List<ScriptletRule>,
    val rawLines: Array<String>,
    val totalNetworkRules: Int,
) {
    val hostsCount: Int get() = hostsSet.size

    fun sourceName(index: Int): String = sourceNames.getOrNull(index).orEmpty()

    fun rawRule(index: Int): String = if (index >= 0 && index < rawLines.size) rawLines[index] else ""

    fun saveBinary(file: File) {
        file.parentFile?.mkdirs()
        DataOutputStream(BufferedOutputStream(FileOutputStream(file), 65536)).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(FORMAT_VERSION)

            out.writeInt(sourceNames.size)
            sourceNames.forEach { out.writeUTF(it) }

            out.writeInt(rawLines.size)
            rawLines.forEach { out.writeUTF(it) }

            out.writeInt(hostsSet.size)
            hostsSet.forEach { domain ->
                out.writeUTF(domain)
                out.writeInt(hostsSourceByDomain[domain] ?: 0)
            }

            val allNetwork = buildList {
                domainBlockRules.values.forEach(::addAll)
                domainAllowRules.values.forEach(::addAll)
                tokenBlockRules.values.forEach(::addAll)
                tokenAllowRules.values.forEach(::addAll)
                addAll(fallbackBlockRules)
                addAll(fallbackAllowRules)
                addAll(importantBlockRules)
                addAll(importantAllowRules)
            }.distinctBy { it.id }

            out.writeInt(allNetwork.size)
            allNetwork.forEach { rule ->
                out.writeInt(rule.id)
                out.writeUTF(rule.pattern)
                var flags = 0
                if (rule.isDomainAnchor) flags = flags or 1
                if (rule.isLeftAnchor) flags = flags or 2
                if (rule.isRightAnchor) flags = flags or 4
                if (rule.isException) flags = flags or 8
                if (rule.isImportant) flags = flags or 16
                if (rule.isHighPriorityManual) flags = flags or 32
                if (rule.thirdPartyOnly) flags = flags or 64
                if (rule.firstPartyOnly) flags = flags or 128
                out.writeInt(flags)
                out.writeInt(rule.typeMask)
                out.writeInt(rule.invertedTypeMask)
                out.writeInt(rule.includeDomains.size)
                rule.includeDomains.forEach { out.writeUTF(it) }
                out.writeInt(rule.excludeDomains.size)
                rule.excludeDomains.forEach { out.writeUTF(it) }
                out.writeUTF(rule.redirectResource.orEmpty())
                out.writeInt(rule.sourceIndex)
                out.writeInt(rule.rawLineIndex)
            }

            val cosmeticHideList = cosmeticHideByDomain.values.flatten().distinctBy { "${it.domains}:${it.selector}" }
            out.writeInt(cosmeticHideList.size)
            cosmeticHideList.forEach { writeCosmetic(out, it) }

            val cosmeticExcList = cosmeticExceptionByDomain.values.flatten().distinctBy { "${it.domains}:${it.selector}" }
            out.writeInt(cosmeticExcList.size)
            cosmeticExcList.forEach { writeCosmetic(out, it) }

            out.writeInt(genericCosmeticSelectors.size)
            genericCosmeticSelectors.forEach { out.writeUTF(it) }

            out.writeInt(scriptletRules.size)
            scriptletRules.forEach { sr ->
                out.writeInt(sr.domains.size)
                sr.domains.forEach { out.writeUTF(it) }
                out.writeInt(sr.excludeDomains.size)
                sr.excludeDomains.forEach { out.writeUTF(it) }
                out.writeUTF(sr.name)
                out.writeInt(sr.args.size)
                sr.args.forEach { out.writeUTF(it) }
                out.writeBoolean(sr.isException)
                out.writeUTF(sr.sourceName)
                out.writeUTF(sr.rawRule)
            }
        }
    }

    private fun writeCosmetic(out: DataOutputStream, rule: CosmeticHideRule) {
        out.writeUTF(rule.id)
        out.writeInt(rule.domains.size)
        rule.domains.forEach { out.writeUTF(it) }
        out.writeUTF(rule.selector)
        out.writeBoolean(rule.enabled)
        out.writeBoolean(rule.isException)
        out.writeUTF(rule.sourceName)
        out.writeUTF(rule.rawRule)
    }

    companion object {
        private const val MAGIC = 0x41424C4B // "ABLK"
        private const val FORMAT_VERSION = 1

        fun empty(): CompiledFilterIndex = CompiledFilterIndex(
            sourceNames = emptyArray(),
            hostsSet = HashSet(),
            hostsSourceByDomain = HashMap(),
            domainBlockRules = HashMap(),
            domainAllowRules = HashMap(),
            tokenBlockRules = HashMap(),
            tokenAllowRules = HashMap(),
            fallbackBlockRules = mutableListOf(),
            fallbackAllowRules = mutableListOf(),
            importantBlockRules = mutableListOf(),
            importantAllowRules = mutableListOf(),
            cosmeticHideByDomain = HashMap(),
            cosmeticExceptionByDomain = HashMap(),
            genericCosmeticSelectors = emptyList(),
            scriptletRules = emptyList(),
            rawLines = emptyArray(),
            totalNetworkRules = 0,
        )

        fun loadBinary(file: File): CompiledFilterIndex? {
            if (!file.exists() || file.length() < 16) return null
            return runCatching {
                DataInputStream(BufferedInputStream(FileInputStream(file), 65536)).use { inp ->
                    if (inp.readInt() != MAGIC) return null
                    if (inp.readInt() != FORMAT_VERSION) return null

                    val sourceCount = inp.readInt()
                    val sourceNames = Array(sourceCount) { inp.readUTF() }

                    val rawCount = inp.readInt()
                    val rawLines = Array(rawCount) { inp.readUTF() }

                    val hostsCount = inp.readInt()
                    val hostsSet = HashSet<String>(hostsCount.coerceAtLeast(16))
                    val hostsSource = HashMap<String, Int>(hostsCount.coerceAtLeast(16))
                    repeat(hostsCount) {
                        val domain = inp.readUTF()
                        val src = inp.readInt()
                        hostsSet.add(domain)
                        hostsSource[domain] = src
                    }

                    val domainBlock = HashMap<String, MutableList<NetworkRule>>()
                    val domainAllow = HashMap<String, MutableList<NetworkRule>>()
                    val tokenBlock = HashMap<String, MutableList<NetworkRule>>()
                    val tokenAllow = HashMap<String, MutableList<NetworkRule>>()
                    val fallbackBlock = mutableListOf<NetworkRule>()
                    val fallbackAllow = mutableListOf<NetworkRule>()
                    val importantBlock = mutableListOf<NetworkRule>()
                    val importantAllow = mutableListOf<NetworkRule>()

                    val ruleCount = inp.readInt()
                    repeat(ruleCount) {
                        val id = inp.readInt()
                        val pattern = inp.readUTF()
                        val flags = inp.readInt()
                        val typeMask = inp.readInt()
                        val invertedTypeMask = inp.readInt()
                        val incCount = inp.readInt()
                        val inc = List(incCount) { inp.readUTF() }
                        val excCount = inp.readInt()
                        val exc = List(excCount) { inp.readUTF() }
                        val redirect = inp.readUTF().ifEmpty { null }
                        val srcIdx = inp.readInt()
                        val rawIdx = inp.readInt()

                        val rule = NetworkRule(
                            id = id,
                            pattern = pattern,
                            isDomainAnchor = (flags and 1) != 0,
                            isLeftAnchor = (flags and 2) != 0,
                            isRightAnchor = (flags and 4) != 0,
                            isException = (flags and 8) != 0,
                            isImportant = (flags and 16) != 0,
                            isHighPriorityManual = (flags and 32) != 0,
                            thirdPartyOnly = (flags and 64) != 0,
                            firstPartyOnly = (flags and 128) != 0,
                            typeMask = typeMask,
                            invertedTypeMask = invertedTypeMask,
                            includeDomains = inc,
                            excludeDomains = exc,
                            redirectResource = redirect,
                            sourceIndex = srcIdx,
                            rawLineIndex = rawIdx,
                        )
                        FilterCompiler.indexNetworkRule(
                            rule,
                            domainBlock,
                            domainAllow,
                            tokenBlock,
                            tokenAllow,
                            fallbackBlock,
                            fallbackAllow,
                            importantBlock,
                            importantAllow,
                        )
                    }

                    val cosmeticHideByDomain = HashMap<String, MutableList<CosmeticHideRule>>()
                    val cosHideCount = inp.readInt()
                    repeat(cosHideCount) {
                        val cr = readCosmetic(inp)
                        cr.domains.forEach { d ->
                            cosmeticHideByDomain.getOrPut(d) { mutableListOf() }.add(cr)
                        }
                    }

                    val cosmeticExcByDomain = HashMap<String, MutableList<CosmeticHideRule>>()
                    val cosExcCount = inp.readInt()
                    repeat(cosExcCount) {
                        val cr = readCosmetic(inp)
                        cr.domains.forEach { d ->
                            cosmeticExcByDomain.getOrPut(d) { mutableListOf() }.add(cr)
                        }
                    }

                    val genCount = inp.readInt()
                    val genSelectors = List(genCount) { inp.readUTF() }

                    val scriptletCount = inp.readInt()
                    val scriptlets = List(scriptletCount) {
                        val dCount = inp.readInt()
                        val doms = List(dCount) { inp.readUTF() }
                        val eCount = inp.readInt()
                        val excs = List(eCount) { inp.readUTF() }
                        val name = inp.readUTF()
                        val aCount = inp.readInt()
                        val args = List(aCount) { inp.readUTF() }
                        val isExc = inp.readBoolean()
                        val src = inp.readUTF()
                        val raw = inp.readUTF()
                        ScriptletRule(doms, excs, name, args, isExc, src, raw)
                    }

                    CompiledFilterIndex(
                        sourceNames = sourceNames,
                        hostsSet = hostsSet,
                        hostsSourceByDomain = hostsSource,
                        domainBlockRules = domainBlock,
                        domainAllowRules = domainAllow,
                        tokenBlockRules = tokenBlock,
                        tokenAllowRules = tokenAllow,
                        fallbackBlockRules = fallbackBlock,
                        fallbackAllowRules = fallbackAllow,
                        importantBlockRules = importantBlock,
                        importantAllowRules = importantAllow,
                        cosmeticHideByDomain = cosmeticHideByDomain,
                        cosmeticExceptionByDomain = cosmeticExcByDomain,
                        genericCosmeticSelectors = genSelectors,
                        scriptletRules = scriptlets,
                        rawLines = rawLines,
                        totalNetworkRules = ruleCount,
                    )
                }
            }.getOrNull()
        }

        private fun readCosmetic(inp: DataInputStream): CosmeticHideRule {
            val id = inp.readUTF()
            val dCount = inp.readInt()
            val doms = List(dCount) { inp.readUTF() }
            val selector = inp.readUTF()
            val enabled = inp.readBoolean()
            val isExc = inp.readBoolean()
            val src = inp.readUTF()
            val raw = inp.readUTF()
            return CosmeticHideRule(id, doms, selector, enabled, isExc, src, raw)
        }
    }
}

data class FilterInputSource(
    val name: String,
    val type: FilterListType,
    val lines: Sequence<String>,
)

object FilterCompiler {
    private val HOSTS_IP_PREFIX = setOf("0.0.0.0", "127.0.0.1", "::1", "fe80::1%lo0")
    private val TOKEN_REGEX = Regex("[a-z0-9]{3,}")
    private val IGNORED_TOKENS = setOf("http", "https", "www", "com", "net", "org", "html", "php", "jsp")

    fun compile(
        sources: List<FilterInputSource>,
        badFilters: Set<String> = emptySet(),
        saveRawFilterLines: Boolean = false,
    ): CompiledFilterIndex {
        val sourceNames = sources.map { it.name }.toTypedArray()
        val rawLinesList = if (saveRawFilterLines) ArrayList<String>() else ArrayList(0)

        val hostsSet = HashSet<String>(16384)
        val hostsSource = HashMap<String, Int>(16384)
        val domainBlock = HashMap<String, MutableList<NetworkRule>>(4096)
        val domainAllow = HashMap<String, MutableList<NetworkRule>>(1024)
        val tokenBlock = HashMap<String, MutableList<NetworkRule>>(4096)
        val tokenAllow = HashMap<String, MutableList<NetworkRule>>(512)
        val fallbackBlock = mutableListOf<NetworkRule>()
        val fallbackAllow = mutableListOf<NetworkRule>()
        val importantBlock = mutableListOf<NetworkRule>()
        val importantAllow = mutableListOf<NetworkRule>()
        val cosmeticHideByDomain = HashMap<String, MutableList<CosmeticHideRule>>()
        val cosmeticExcByDomain = HashMap<String, MutableList<CosmeticHideRule>>()
        val genericCosmetics = ArrayList<String>()
        val scriptlets = ArrayList<ScriptletRule>()

        // Pre-pass: collect $badfilter declarations inside input
        val disabledRules = HashSet<String>(badFilters)
        var nextId = 1

        sources.forEachIndexed { sourceIdx, src ->
            val isHighPriority = src.type == FilterListType.MANUAL_HIGH_PRIORITY
            src.lines.forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("!") || line.startsWith("[Adblock")) return@forEach
                if (src.type == FilterListType.HOSTS) {
                    if (line.startsWith("#")) return@forEach
                    parseHostsLine(line)?.forEach { domain ->
                        if (domain != "localhost" && domain != "localhost.localdomain" && domain !in disabledRules) {
                            hostsSet.add(domain)
                            hostsSource[domain] = sourceIdx
                        }
                    }
                    return@forEach
                }

                if (line.startsWith("#") && !line.startsWith("##") && !line.startsWith("#@#") && !line.startsWith("#+js(")) {
                    return@forEach
                }
                if (line in disabledRules) return@forEach

                // Cosmetic / Scriptlet rules
                if (line.contains("##") || line.contains("#@#") || line.startsWith("#+js(")) {
                    parseCosmeticOrScriptlet(
                        line = line,
                        sourceName = src.name,
                        cosmeticHideByDomain = cosmeticHideByDomain,
                        cosmeticExcByDomain = cosmeticExcByDomain,
                        genericCosmetics = genericCosmetics,
                        scriptlets = scriptlets,
                    )
                    return@forEach
                }

                val rawLineIndex = if (saveRawFilterLines) {
                    rawLinesList.add(line)
                    rawLinesList.lastIndex
                } else {
                    -1
                }

                val parsed = parseNetworkRule(
                    line = line,
                    id = nextId++,
                    sourceIndex = sourceIdx,
                    rawLineIndex = rawLineIndex,
                    isHighPriorityManual = isHighPriority,
                ) ?: return@forEach

                if (parsed.isBadFilter) {
                    disabledRules.add(parsed.cleanedBaseRule)
                    return@forEach
                }

                indexNetworkRule(
                    rule = parsed.rule,
                    domainBlock = domainBlock,
                    domainAllow = domainAllow,
                    tokenBlock = tokenBlock,
                    tokenAllow = tokenAllow,
                    fallbackBlock = fallbackBlock,
                    fallbackAllow = fallbackAllow,
                    importantBlock = importantBlock,
                    importantAllow = importantAllow,
                )
            }
        }

        // Remove any rules flagged by $badfilter in the lists themselves
        if (disabledRules.size > badFilters.size && saveRawFilterLines) {
            // Raw line comparison is available when saving raw lines
            val filterOut: (MutableList<NetworkRule>) -> Unit = { list ->
                list.removeAll { it.rawLineIndex >= 0 && rawLinesList[it.rawLineIndex] in disabledRules }
            }
            domainBlock.values.forEach(filterOut)
            domainAllow.values.forEach(filterOut)
            tokenBlock.values.forEach(filterOut)
            tokenAllow.values.forEach(filterOut)
            filterOut(fallbackBlock)
            filterOut(fallbackAllow)
            filterOut(importantBlock)
            filterOut(importantAllow)
        }

        return CompiledFilterIndex(
            sourceNames = sourceNames,
            hostsSet = hostsSet,
            hostsSourceByDomain = hostsSource,
            domainBlockRules = domainBlock,
            domainAllowRules = domainAllow,
            tokenBlockRules = tokenBlock,
            tokenAllowRules = tokenAllow,
            fallbackBlockRules = fallbackBlock,
            fallbackAllowRules = fallbackAllow,
            importantBlockRules = importantBlock,
            importantAllowRules = importantAllow,
            cosmeticHideByDomain = cosmeticHideByDomain,
            cosmeticExceptionByDomain = cosmeticExcByDomain,
            genericCosmeticSelectors = genericCosmetics.distinct(),
            scriptletRules = scriptlets,
            rawLines = rawLinesList.toTypedArray(),
            totalNetworkRules = nextId - 1,
        )
    }

    internal fun parseHostsLine(line: String): List<String>? {
        val noComment = line.substringBefore('#').trim()
        if (noComment.isEmpty()) return null
        val parts = noComment.split(Regex("\\s+"))
        if (parts.size < 2) return null
        if (parts[0] !in HOSTS_IP_PREFIX) return null
        return parts.drop(1)
            .map { it.trim().trimEnd('.').lowercase() }
            .filter { it.isNotEmpty() && it.contains('.') && !it.contains('/') }
    }

    private data class ParsedRuleResult(
        val rule: NetworkRule,
        val isBadFilter: Boolean = false,
        val cleanedBaseRule: String = "",
    )

    private fun parseNetworkRule(
        line: String,
        id: Int,
        sourceIndex: Int,
        rawLineIndex: Int,
        isHighPriorityManual: Boolean,
    ): ParsedRuleResult? {
        var work = line
        var isException = false
        if (work.startsWith("@@")) {
            isException = true
            work = work.substring(2)
        }
        if (work.isEmpty()) return null

        // Split options after last unescaped '$'
        var patternPart = work
        var optionsPart = ""
        val dollarIdx = work.lastIndexOf('$')
        if (dollarIdx > 0 && !work.startsWith("/")) {
            val candidateOpts = work.substring(dollarIdx + 1)
            if (candidateOpts.isNotEmpty() && !candidateOpts.contains('/')) {
                patternPart = work.substring(0, dollarIdx)
                optionsPart = candidateOpts
            }
        }
        if (patternPart.isEmpty()) return null

        var isImportant = isHighPriorityManual
        var isBadFilter = false
        var thirdPartyOnly = false
        var firstPartyOnly = false
        var typeMask = 0
        var invertedTypeMask = 0
        val includeDomains = mutableListOf<String>()
        val excludeDomains = mutableListOf<String>()
        var redirectResource: String? = null

        if (optionsPart.isNotEmpty()) {
            optionsPart.split(',').forEach { rawOpt ->
                val opt = rawOpt.trim()
                if (opt.isEmpty()) return@forEach
                val lower = opt.lowercase()
                when {
                    lower == "important" -> isImportant = true
                    lower == "badfilter" -> isBadFilter = true
                    lower == "third-party" || lower == "3p" -> thirdPartyOnly = true
                    lower == "~third-party" || lower == "first-party" || lower == "1p" -> firstPartyOnly = true
                    lower.startsWith("domain=") -> {
                        opt.substringAfter('=').split('|').forEach { d ->
                            val dom = d.trim().lowercase()
                            if (dom.startsWith("~")) {
                                excludeDomains += dom.substring(1).removePrefix("www.")
                            } else if (dom.isNotEmpty()) {
                                includeDomains += dom.removePrefix("www.")
                            }
                        }
                    }
                    lower.startsWith("redirect=") || lower.startsWith("redirect-rule=") -> {
                        redirectResource = opt.substringAfter('=').trim()
                    }
                    lower.startsWith("~") -> {
                        FilterResourceType.fromOption(lower.substring(1))?.let {
                            invertedTypeMask = invertedTypeMask or it.bit
                        }
                    }
                    else -> {
                        FilterResourceType.fromOption(lower)?.let {
                            typeMask = typeMask or it.bit
                        }
                    }
                }
            }
        }

        // Ignore unsupported regex-only rules safely for now
        if (patternPart.startsWith("/") && patternPart.endsWith("/") && patternPart.length > 2) {
            return null
        }

        var isDomainAnchor = false
        var isLeftAnchor = false
        var isRightAnchor = false

        if (patternPart.startsWith("||")) {
            isDomainAnchor = true
            patternPart = patternPart.substring(2)
        } else if (patternPart.startsWith("|")) {
            isLeftAnchor = true
            patternPart = patternPart.substring(1)
        }
        if (patternPart.endsWith("|")) {
            isRightAnchor = true
            patternPart = patternPart.dropLast(1)
        }
        patternPart = patternPart.lowercase()
        if (patternPart.isEmpty()) return null

        val rule = NetworkRule(
            id = id,
            pattern = patternPart,
            isDomainAnchor = isDomainAnchor,
            isLeftAnchor = isLeftAnchor,
            isRightAnchor = isRightAnchor,
            isException = isException,
            isImportant = isImportant,
            isHighPriorityManual = isHighPriorityManual,
            thirdPartyOnly = thirdPartyOnly,
            firstPartyOnly = firstPartyOnly,
            typeMask = typeMask,
            invertedTypeMask = invertedTypeMask,
            includeDomains = includeDomains,
            excludeDomains = excludeDomains,
            redirectResource = redirectResource,
            sourceIndex = sourceIndex,
            rawLineIndex = rawLineIndex,
        )
        return ParsedRuleResult(
            rule = rule,
            isBadFilter = isBadFilter,
            cleanedBaseRule = line.replace(",badfilter", "").replace("\$badfilter", ""),
        )
    }

    private fun parseCosmeticOrScriptlet(
        line: String,
        sourceName: String,
        cosmeticHideByDomain: HashMap<String, MutableList<CosmeticHideRule>>,
        cosmeticExcByDomain: HashMap<String, MutableList<CosmeticHideRule>>,
        genericCosmetics: MutableList<String>,
        scriptlets: MutableList<ScriptletRule>,
    ) {
        val isException = line.contains("#@#")
        val sep = if (isException) "#@#" else "##"
        val sepIdx = line.indexOf(sep)
        if (sepIdx < 0 && line.startsWith("#+js(")) {
            parseScriptlet(emptyList(), emptyList(), line.substring(1), false, sourceName, line)?.let(scriptlets::add)
            return
        }
        if (sepIdx < 0) return

        val domainsRaw = line.substring(0, sepIdx).trim()
        val body = line.substring(sepIdx + sep.length).trim()
        if (body.isEmpty()) return

        val includeDomains = mutableListOf<String>()
        val excludeDomains = mutableListOf<String>()
        if (domainsRaw.isNotEmpty()) {
            domainsRaw.split(',').forEach { raw ->
                val d = raw.trim().lowercase()
                if (d.startsWith("~")) excludeDomains += d.substring(1) else if (d.isNotEmpty()) includeDomains += d
            }
        }

        if (body.startsWith("+js(") && body.endsWith(")")) {
            parseScriptlet(includeDomains, excludeDomains, body, isException, sourceName, line)?.let(scriptlets::add)
            return
        }

        // Skip unsupported procedural cosmetic filters like :has-text(...) for CSS injection
        if (body.contains(":has-text(") || body.contains(":upward(") || body.contains(":xpath(")) {
            return
        }

        if (includeDomains.isEmpty()) {
            if (!isException) {
                genericCosmetics.add(body)
            }
        } else {
            val cr = CosmeticHideRule(
                id = "${sourceName}:${line.hashCode()}",
                domains = includeDomains,
                selector = body,
                isException = isException,
                sourceName = sourceName,
                rawRule = line,
            )
            val targetMap = if (isException) cosmeticExcByDomain else cosmeticHideByDomain
            includeDomains.forEach { domain ->
                targetMap.getOrPut(domain) { mutableListOf() }.add(cr)
            }
        }
    }

    private fun parseScriptlet(
        domains: List<String>,
        excludeDomains: List<String>,
        body: String,
        isException: Boolean,
        sourceName: String,
        rawRule: String,
    ): ScriptletRule? {
        val inner = body.removePrefix("+js(").removeSuffix(")").trim()
        if (inner.isEmpty()) return null
        val parts = inner.split(',').map { it.trim().trim('"', '\'') }
        val name = parts.firstOrNull().orEmpty()
        if (name.isEmpty()) return null
        return ScriptletRule(
            domains = domains,
            excludeDomains = excludeDomains,
            name = name,
            args = parts.drop(1),
            isException = isException,
            sourceName = sourceName,
            rawRule = rawRule,
        )
    }

    internal fun indexNetworkRule(
        rule: NetworkRule,
        domainBlock: HashMap<String, MutableList<NetworkRule>>,
        domainAllow: HashMap<String, MutableList<NetworkRule>>,
        tokenBlock: HashMap<String, MutableList<NetworkRule>>,
        tokenAllow: HashMap<String, MutableList<NetworkRule>>,
        fallbackBlock: MutableList<NetworkRule>,
        fallbackAllow: MutableList<NetworkRule>,
        importantBlock: MutableList<NetworkRule>,
        importantAllow: MutableList<NetworkRule>,
    ) {
        if (rule.isImportant || rule.isHighPriorityManual) {
            if (rule.isException) importantAllow.add(rule) else importantBlock.add(rule)
            return
        }

        if (rule.isDomainAnchor) {
            val anchorDomain = extractAnchorDomain(rule.pattern)
            if (anchorDomain != null) {
                val map = if (rule.isException) domainAllow else domainBlock
                map.getOrPut(anchorDomain) { mutableListOf() }.add(rule)
                return
            }
        }

        val token = bestToken(rule.pattern)
        if (token != null) {
            val map = if (rule.isException) tokenAllow else tokenBlock
            map.getOrPut(token) { mutableListOf() }.add(rule)
        } else {
            if (rule.isException) fallbackAllow.add(rule) else fallbackBlock.add(rule)
        }
    }

    private fun extractAnchorDomain(pattern: String): String? {
        val end = pattern.indexOfAny(charArrayOf('/', '^', '*', '?', '#'))
        val host = if (end >= 0) pattern.substring(0, end) else pattern
        return if (host.isNotEmpty() && host.contains('.') && !host.contains(':')) {
            host.trimEnd('.').lowercase()
        } else {
            null
        }
    }

    internal fun bestToken(pattern: String): String? {
        var best: String? = null
        TOKEN_REGEX.findAll(pattern).forEach { match ->
            val value = match.value
            if (value in IGNORED_TOKENS) return@forEach
            if (best == null || value.length > best!!.length) {
                best = value
            }
        }
        return best
    }

    internal fun extractUrlTokens(lowerUrl: String): Set<String> {
        val tokens = HashSet<String>(16)
        TOKEN_REGEX.findAll(lowerUrl).forEach { match ->
            val value = match.value
            if (value !in IGNORED_TOKENS) {
                tokens.add(value)
            }
        }
        return tokens
    }
}
