package com.ariaboost.app.component.adblock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single per-domain temporary kill-switch suspending ad blocker, popup blocker,
 * cosmetic filters, userscripts, media capture, and header modifications.
 */
object SiteAddonPauseManager {
    private val _pausedDomains = MutableStateFlow<Set<String>>(emptySet())
    val pausedDomains: StateFlow<Set<String>> = _pausedDomains.asStateFlow()

    fun isPaused(urlOrDomain: String): Boolean {
        val domain = AdblockDomainUtils.normalizeDomain(urlOrDomain)
        if (domain.isEmpty()) return false
        return _pausedDomains.value.any { AdblockDomainUtils.domainMatches(domain, it) }
    }

    fun toggle(urlOrDomain: String): Boolean {
        val domain = AdblockDomainUtils.normalizeDomain(urlOrDomain)
        if (domain.isEmpty()) return false
        val current = _pausedDomains.value
        return if (domain in current) {
            _pausedDomains.value = current - domain
            false
        } else {
            _pausedDomains.value = current + domain
            true
        }
    }

    fun setPaused(urlOrDomain: String, paused: Boolean) {
        val domain = AdblockDomainUtils.normalizeDomain(urlOrDomain)
        if (domain.isEmpty()) return
        _pausedDomains.value = if (paused) _pausedDomains.value + domain else _pausedDomains.value - domain
    }

    fun clearAll() {
        _pausedDomains.value = emptySet()
    }
}
