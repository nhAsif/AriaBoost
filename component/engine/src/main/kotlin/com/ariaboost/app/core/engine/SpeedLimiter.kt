package com.ariaboost.app.component.engine

import kotlinx.coroutines.delay

/**
 * Simple synchronized token-bucket rate limiter in bytes per second.
 * A limit of 0 disables throttling.
 */
class SpeedLimiter(@Volatile var bytesPerSecLimit: Long = 0L) {
    private var availableTokens: Double = 0.0
    private var lastRefillNanos: Long = System.nanoTime()
    private val lock = Any()

    suspend fun acquire(bytes: Int) {
        if (bytes <= 0) return
        while (true) {
            val limit = bytesPerSecLimit
            if (limit <= 0L) return
            val sleepMs = synchronized(lock) {
                val now = System.nanoTime()
                val elapsedSec = ((now - lastRefillNanos).coerceAtLeast(0L)) / 1_000_000_000.0
                lastRefillNanos = now
                val capacity = (limit.toDouble()).coerceAtLeast(bytes.toDouble())
                availableTokens = (availableTokens + elapsedSec * limit).coerceAtMost(capacity)
                if (availableTokens >= bytes) {
                    availableTokens -= bytes
                    0L
                } else {
                    val deficit = bytes - availableTokens
                    ((deficit / limit) * 1000.0).toLong().coerceAtLeast(1L)
                }
            }
            if (sleepMs == 0L) return
            delay(sleepMs)
        }
    }
}
