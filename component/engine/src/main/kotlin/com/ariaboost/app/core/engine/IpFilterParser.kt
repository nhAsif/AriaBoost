package com.ariaboost.app.component.engine

data class IpFilterRule(
    val startIp: String,
    val endIp: String,
    val description: String = "",
)

data class IpFilterParseResult(
    val rules: List<IpFilterRule>,
    val skippedLines: Int,
)

/**
 * Validates and parses common BitTorrent IP blocklist formats:
 * - `.dat` (eMule): `001.002.003.004 - 001.002.003.255 , 000 , Description`
 * - `.p2p` (PeerGuardian): `Description:1.2.3.4-1.2.3.255`
 */
object IpFilterParser {
    private val IPV4_PART = """(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})"""
    private val DAT_REGEX = Regex("""^\s*$IPV4_PART\s*-\s*$IPV4_PART\s*(?:,\s*\d+\s*(?:,\s*(.*))?)?$""")
    private val P2P_REGEX = Regex("""^\s*([^:]*?)\s*:\s*$IPV4_PART\s*-\s*$IPV4_PART\s*$""")

    fun parse(content: String): IpFilterParseResult {
        val rules = ArrayList<IpFilterRule>()
        var skipped = 0

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue

            val datMatch = DAT_REGEX.matchEntire(line)
            if (datMatch != null) {
                val start = datMatch.groupValues[1]
                val end = datMatch.groupValues[2]
                val desc = datMatch.groupValues.getOrElse(3) { "" }.trim()
                if (isValidIpv4(start) && isValidIpv4(end)) {
                    rules.add(IpFilterRule(normalizeIpv4(start), normalizeIpv4(end), desc))
                } else {
                    skipped++
                }
                continue
            }

            val p2pMatch = P2P_REGEX.matchEntire(line)
            if (p2pMatch != null) {
                val desc = p2pMatch.groupValues[1].trim()
                val start = p2pMatch.groupValues[2]
                val end = p2pMatch.groupValues[3]
                if (isValidIpv4(start) && isValidIpv4(end)) {
                    rules.add(IpFilterRule(normalizeIpv4(start), normalizeIpv4(end), desc))
                } else {
                    skipped++
                }
                continue
            }

            skipped++
        }

        return IpFilterParseResult(rules = rules, skippedLines = skipped)
    }

    private fun isValidIpv4(ip: String): Boolean {
        val parts = ip.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            val n = part.toIntOrNull() ?: return@all false
            n in 0..255
        }
    }

    private fun normalizeIpv4(ip: String): String =
        ip.split('.').joinToString(".") { it.toInt().toString() }
}
