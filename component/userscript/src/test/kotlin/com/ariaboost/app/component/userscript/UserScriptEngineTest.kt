package com.ariaboost.app.component.userscript

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class UserScriptEngineTest {

    @Test
    fun `parses metadata including wildcards, regex includes, excludes, and rejects raw TLDs`() {
        val source = """
            // ==UserScript==
            // @name         Sample Helper
            // @namespace    https://ariaboost.test/
            // @version      2.1.0
            // @description  Test script
            // @match        *://*.example.com/app/*
            // @include      /https:\/\/docs\.test\/page\/\d+/i
            // @exclude      *://admin.example.com/*
            // @grant        GM_getValue
            // @grant        GM_cookie
            // @connect      api.example.com
            // @connect      com
            // @connect      co.uk
            // @connect      *
            // @run-at       document-start
            // @updateURL    https://example.com/sample.user.js
            // ==/UserScript==
            console.log("hi");
        """.trimIndent()

        val meta = UserScriptMetadataParser.parse(source)
        assertEquals("Sample Helper", meta.name)
        assertEquals("2.1.0", meta.version)
        assertEquals(UserScriptRunAt.DOCUMENT_START, meta.runAt)
        assertTrue(meta.requestsCookieApi)
        assertTrue(meta.requestsWildcardConnect)
        assertTrue(meta.connects.contains("api.example.com"))
        assertTrue(meta.invalidConnects.contains("com"))
        assertTrue(meta.invalidConnects.contains("co.uk"))

        assertTrue(UserScriptMetadataParser.matchesUrl(meta, "https://www.example.com/app/home"))
        assertTrue(UserScriptMetadataParser.matchesUrl(meta, "https://docs.test/page/42"))
        assertFalse(UserScriptMetadataParser.matchesUrl(meta, "https://admin.example.com/app/secret"))
        assertFalse(UserScriptMetadataParser.matchesUrl(meta, "https://other.org/"))
        assertTrue(UserScriptMetadataParser.isUserScriptInstallUrl("https://greasyfork.org/scripts/123.user.js?v=1"))
    }

    @Test
    fun `KV storage persists across instances and fires change listeners`() {
        val dir = Files.createTempDirectory("us_storage_test").toFile()
        try {
            val storage = UserScriptStorage(dir)
            var observedOld: String? = "INIT"
            var observedNew: String? = null
            storage.addChangeListener("s1", "theme", "listener1") { _, oldV, newV ->
                observedOld = oldV
                observedNew = newV
            }
            storage.setValue("s1", "theme", "\"dark\"")
            assertEquals("\"dark\"", storage.getValue("s1", "theme"))
            assertEquals(null, observedOld)
            assertEquals("\"dark\"", observedNew)

            // Reload from disk
            val reloaded = UserScriptStorage(dir)
            assertEquals("\"dark\"", reloaded.getValue("s1", "theme"))
            assertEquals(listOf("theme"), reloaded.listValues("s1"))

            reloaded.deleteValue("s1", "theme")
            assertEquals(null, reloaded.getValue("s1", "theme"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `permission escalation diff detects new connect and GM_cookie`() {
        val oldMeta = UserScriptMetadata(
            name = "Demo",
            version = "1.0",
            matches = listOf("https://example.com/*"),
            grants = listOf("GM_getValue"),
            connects = listOf("api.example.com"),
        )
        val sameMeta = oldMeta.copy(version = "1.1")
        assertFalse(UserScriptPermissionStore.computeEscalationDiff(oldMeta, sameMeta).hasEscalation)

        val escalatedMeta = oldMeta.copy(
            version = "2.0",
            grants = listOf("GM_getValue", "GM_cookie"),
            connects = listOf("api.example.com", "evil.tracker.net", "*"),
        )
        val diff = UserScriptPermissionStore.computeEscalationDiff(oldMeta, escalatedMeta)
        assertTrue(diff.hasEscalation)
        assertTrue(diff.addedCookieGrant)
        assertTrue(diff.addedWildcardConnect)
        assertTrue(diff.addedConnects.contains("evil.tracker.net"))
    }

    @Test
    fun `log store prunes entries older than 3 days and enforces size cap`() {
        val tmp = File.createTempFile("us_logs_test", ".json")
        try {
            val now = 10_000_000_000L
            val fourDaysAgo = now - (4L * 24L * 60L * 60L * 1000L)
            val store = UserScriptLogStore(tmp, maxStorageBytes = 1_000L, retentionDays = 3L)
            store.log("s1", "OldScript", "too old", "INFO", timestampMs = fourDaysAgo)
            store.log("s1", "NewScript", "fresh log", "INFO", timestampMs = now)
            store.prune(now)

            assertEquals(1, store.entries.value.size)
            assertEquals("fresh log", store.entries.value.first().message)

            // Add big entry to trigger size cap
            store.log("s1", "Big", "x".repeat(600), "WARN", timestampMs = now + 1000L)
            store.prune(now + 1000L)
            assertTrue(store.entries.value.size <= 1)
        } finally {
            tmp.delete()
        }
    }
}
