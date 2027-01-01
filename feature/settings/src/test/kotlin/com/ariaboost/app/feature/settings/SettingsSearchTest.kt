package com.ariaboost.app.feature.settings

import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    @Test
    fun findsSdkAndDiagnosticsEntries() {
        val sdkResults = searchSettingsRegistry("signature")
        assertTrue(sdkResults.any { it.key == "sdk_access" })

        val diagResults = searchSettingsRegistry("redact")
        assertTrue(diagResults.any { it.key == "diagnostics" })

        val tileResults = searchSettingsRegistry("quick settings")
        assertTrue(tileResults.any { it.key == "qs_tiles" })
    }

    @Test
    fun emptyQueryReturnsAllEntries() {
        assertTrue(searchSettingsRegistry("").size == SettingsRegistry.entries.size)
    }

    @Test
    fun everyRegistryEntryHasASearchTarget() {
        val unmapped = SettingsRegistry.entries.filter { resolveSettingsSearchTarget(it.key) == null }
        assertTrue("Unmapped settings search entries: ${unmapped.map { it.key }}", unmapped.isEmpty())
    }
}
