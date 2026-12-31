package com.ariaboost.app.integration.downloadengine

import com.ariaboost.app.component.downloads.DownloadCategory
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadExportImportTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun jsonBundleAndSingleRoundTrip() {
        val tasks = listOf(
            fakeTask(
                id = "1",
                url = "https://example.com/archive.tar.gz",
                fileName = "archive.tar.gz",
                saveDir = "/downloads/archives",
                referer = "https://example.com/",
                connections = 12,
                kind = DownloadKind.URI,
            ),
            fakeTask(
                id = "2",
                url = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567",
                fileName = "linux.iso",
                saveDir = "/downloads/torrents",
                connections = 4,
                kind = DownloadKind.MAGNET,
            ),
        )

        val bundleJson = DownloadExportImport.exportJson(tasks)
        assertTrue(bundleJson.contains("ariaboost-v1"))
        val importedBundle = DownloadExportImport.importAuto(bundleJson)
        assertEquals(2, importedBundle.size)
        assertEquals("https://example.com/archive.tar.gz", importedBundle[0].url)
        assertEquals("archive.tar.gz", importedBundle[0].fileName)
        assertEquals("/downloads/archives", importedBundle[0].saveDir)
        assertEquals("https://example.com/", importedBundle[0].referer)
        assertEquals(12, importedBundle[0].connections)
        assertEquals(DownloadKind.URI, importedBundle[0].kind)
        assertEquals(DownloadKind.MAGNET, importedBundle[1].kind)

        val singleJson = DownloadExportImport.exportSingleJson(tasks[0])
        val importedSingle = DownloadExportImport.importAuto(singleJson)
        assertEquals(1, importedSingle.size)
        assertEquals(tasks[0].url, importedSingle[0].url)
        assertEquals(tasks[0].fileName, importedSingle[0].fileName)
    }

    @Test
    fun importJsonArrayAndSkipMalformedOrDisallowedEntries() {
        val raw = """
            [
              {"url": "https://ok.example/file.bin", "fileName": "file.bin", "connections": 6},
              {"url": "javascript:alert(1)", "fileName": "bad.js"},
              {"url": ""}
            ]
        """.trimIndent()

        val imported = DownloadExportImport.importAuto(raw)
        assertEquals(1, imported.size)
        assertEquals("https://ok.example/file.bin", imported[0].url)
        assertEquals(6, imported[0].connections)

        assertTrue(DownloadExportImport.importAuto("{not valid json").isEmpty())
        assertTrue(DownloadExportImport.importAuto("[{broken").isEmpty())
    }

    @Test
    fun oneDmBlockRoundTripAndHeaders() {
        val tasks = listOf(
            fakeTask(
                id = "1",
                url = "https://cdn.example.com/video.mp4",
                fileName = "video.mp4",
                saveDir = "/downloads/video",
                referer = "https://example.com/watch",
            ),
            fakeTask(
                id = "2",
                url = "https://cdn.example.com/audio.mp3",
                fileName = "audio.mp3",
                saveDir = "/downloads/music",
            ),
        )

        val exported = DownloadExportImport.export1dmText(tasks)
        val imported = DownloadExportImport.importAuto(exported)
        assertEquals(2, imported.size)
        assertEquals("https://cdn.example.com/video.mp4", imported[0].url)
        assertEquals("video.mp4", imported[0].fileName)
        assertEquals("/downloads/video", imported[0].saveDir)
        assertEquals("https://example.com/watch", imported[0].referer)
        assertEquals("audio.mp3", imported[1].fileName)

        val withHeaders = """
            url=https://secure.example.com/doc.pdf
            filename=doc.pdf
            header=Authorization: Bearer token
            header=X-Test: 1
            user-agent=AriaBoost/1.0

            url=file:///etc/passwd
            filename=passwd
        """.trimIndent()

        val parsed = DownloadExportImport.importAuto(withHeaders)
        assertEquals(1, parsed.size)
        assertEquals(listOf("Authorization: Bearer token", "X-Test: 1"), parsed[0].headers)
        assertEquals("AriaBoost/1.0", parsed[0].userAgent)
    }

    @Test
    fun plainLinkListSkipsDisallowedSchemes() {
        val exported = DownloadExportImport.exportLinkList(
            listOf(
                fakeTask(id = "1", url = "https://example.com/a.zip"),
                fakeTask(id = "2", url = "ftp://example.com/b.zip"),
            ),
        )
        assertEquals("https://example.com/a.zip\nftp://example.com/b.zip", exported)

        val mixed = """
            # comment line
            https://example.com/a.zip
            javascript:void(0)
            file:///tmp/secret
            ftp://example.com/b.zip

            magnet:?xt=urn:btih:abcdef
            data:text/plain;base64,SGVsbG8=
        """.trimIndent()

        val imported = DownloadExportImport.importAuto(mixed)
        assertEquals(
            listOf(
                "https://example.com/a.zip",
                "ftp://example.com/b.zip",
                "magnet:?xt=urn:btih:abcdef",
            ),
            imported.map { it.url },
        )
    }

    @Test
    fun findLeftoverPartFilesExcludesActiveTasks() {
        val dir = tempDir.newFolder("downloads")
        tempDir.newFile("downloads/active.iso")
        tempDir.newFile("downloads/active.iso.aria2")
        tempDir.newFile("downloads/other-active.mp4.part")
        val staleAria2 = tempDir.newFile("downloads/stale.zip.aria2")
        val stalePart = tempDir.newFile("downloads/stale.bin.part")
        tempDir.newFile("downloads/finished.pdf")

        val leftovers = DownloadExportImport.findLeftoverPartFiles(
            dir = dir,
            activeTaskNames = setOf("active.iso", "other-active.mp4"),
        ).map { it.name }.toSet()

        assertEquals(setOf(staleAria2.name, stalePart.name), leftovers)
    }

    private fun fakeTask(
        id: String,
        url: String,
        fileName: String = "file.bin",
        saveDir: String = "/tmp",
        referer: String = "",
        connections: Int = 8,
        kind: DownloadKind = DownloadKind.URI,
    ) = DownloadTask(
        id = id,
        aria2Gid = null,
        url = url,
        mirrors = emptyList(),
        fileName = fileName,
        saveDir = saveDir,
        safTreeUri = null,
        stagingDir = null,
        category = DownloadCategory.OTHER,
        kind = kind,
        status = DownloadStatus.COMPLETE,
        totalBytes = 0,
        completedBytes = 0,
        uploadedBytes = 0,
        downloadSpeed = 0,
        uploadSpeed = 0,
        connections = connections,
        activeConnections = 0,
        seeders = 0,
        maxSpeedBytesPerSec = 0,
        queueOrder = 0,
        errorCode = null,
        errorMessage = null,
        infoHash = null,
        seedRatio = 0.0,
        seedTimeMinutes = 0,
        createdAt = 0,
        updatedAt = 0,
        completedAt = null,
        referer = referer,
    )
}
