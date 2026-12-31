package com.ariaboost.app.component.extractors

import com.ariaboost.app.common.utils.DownloadUtils
import java.math.BigInteger

data class BatchPatternConfig(
    val pattern: String,
    val from: BigInteger = BigInteger.ZERO,
    val to: BigInteger = BigInteger.valueOf(100),
    val digits: Int = 1,
    val step: BigInteger = BigInteger.ONE,
)

data class BatchPreview(
    val totalCount: BigInteger,
    val firstUrl: String?,
    val lastUrl: String?,
    val sampleUrls: List<String>,
    val error: String? = null,
) {
    val isValid: Boolean get() = error == null && totalCount > BigInteger.ZERO
}

object BatchUrlGenerator {
    const val WILDCARD = "*"
    const val DEFAULT_CHUNK_SIZE = 100
    private val maxReasonableDigits = 64

    fun validate(config: BatchPatternConfig): String? {
        val trimmed = config.pattern.trim()
        if (trimmed.isEmpty()) return "Enter a URL pattern."
        if (!DownloadUtils.isAllowedScheme(trimmed)) {
            return "URL must start with http://, https://, ftp://, or sftp://."
        }
        if (!trimmed.contains(WILDCARD)) {
            return "URL pattern must contain at least one '*' wildcard."
        }
        if (config.digits < 1 || config.digits > maxReasonableDigits) {
            return "Digits must be between 1 and $maxReasonableDigits."
        }
        if (config.step <= BigInteger.ZERO) {
            return "Step must be greater than 0."
        }
        if (config.from < BigInteger.ZERO || config.to < BigInteger.ZERO) {
            return "Range values must be 0 or greater."
        }
        if (config.to < config.from) {
            return "'To' must be greater than or equal to 'From'."
        }
        return null
    }

    fun count(config: BatchPatternConfig): BigInteger {
        if (validate(config) != null) return BigInteger.ZERO
        val span = config.to.subtract(config.from)
        return span.divide(config.step).add(BigInteger.ONE)
    }

    fun formatValue(value: BigInteger, digits: Int): String {
        val raw = value.toString()
        return if (raw.length < digits) raw.padStart(digits, '0') else raw
    }

    fun applyValue(pattern: String, value: BigInteger, digits: Int): String {
        val formatted = formatValue(value, digits)
        return pattern.trim().replace(WILDCARD, formatted)
    }

    fun generateSequence(config: BatchPatternConfig): Sequence<String> = sequence {
        if (validate(config) != null) return@sequence
        val trimmedPattern = config.pattern.trim()
        var current = config.from
        while (current <= config.to) {
            yield(trimmedPattern.replace(WILDCARD, formatValue(current, config.digits)))
            current = current.add(config.step)
        }
    }

    fun preview(config: BatchPatternConfig, sampleLimit: Int = 5): BatchPreview {
        val error = validate(config)
        if (error != null) {
            return BatchPreview(
                totalCount = BigInteger.ZERO,
                firstUrl = null,
                lastUrl = null,
                sampleUrls = emptyList(),
                error = error,
            )
        }
        val total = count(config)
        val first = applyValue(config.pattern, config.from, config.digits)
        val lastIndex = total.subtract(BigInteger.ONE)
        val lastValue = config.from.add(lastIndex.multiply(config.step))
        val last = applyValue(config.pattern, lastValue, config.digits)
        val samples = generateSequence(config).take(sampleLimit.coerceAtLeast(1)).toList()
        return BatchPreview(
            totalCount = total,
            firstUrl = first,
            lastUrl = last,
            sampleUrls = samples,
        )
    }

    fun generateChunked(
        config: BatchPatternConfig,
        chunkSize: Int = DEFAULT_CHUNK_SIZE,
        maxItems: Long = Long.MAX_VALUE,
    ): Sequence<List<String>> = sequence {
        val safeChunk = chunkSize.coerceAtLeast(1)
        val batch = ArrayList<String>(safeChunk)
        var emitted = 0L
        for (url in generateSequence(config)) {
            if (emitted >= maxItems) break
            batch.add(url)
            emitted++
            if (batch.size >= safeChunk) {
                yield(batch.toList())
                batch.clear()
            }
        }
        if (batch.isNotEmpty()) {
            yield(batch.toList())
        }
    }
}
