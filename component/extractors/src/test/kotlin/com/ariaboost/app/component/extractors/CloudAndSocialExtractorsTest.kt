package com.ariaboost.app.component.extractors

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class CloudAndSocialExtractorsTest {

    @Test
    fun googleDriveParsesUrlsConfirmPageFolderAndErrors() {
        val fileParsed = GoogleDriveExtractor.parseDriveUrl("https://drive.google.com/file/d/1AbCdEfGhIjKlMnOp/view?usp=sharing")
        assertNotNull(fileParsed)
        assertEquals("1AbCdEfGhIjKlMnOp", fileParsed!!.id)
        assertEquals(false, fileParsed.isFolder)

        val folderParsed = GoogleDriveExtractor.parseDriveUrl("https://drive.google.com/drive/folders/9ZzYyXxWwVvUuTtSs")
        assertNotNull(folderParsed)
        assertEquals("9ZzYyXxWwVvUuTtSs", folderParsed!!.id)
        assertEquals(true, folderParsed.isFolder)

        val extractor = GoogleDriveExtractor()
        val confirmHtml = """
            <form action="/download">
              <span class="uc-name-size"><a href="#">Archive.zip</a></span>
              <input type="hidden" name="confirm" value="t_abc123" />
              <input type="hidden" name="uuid" value="u-999" />
            </form>
        """.trimIndent()
        val confirmResult = extractor.parseConfirmPageHtml(confirmHtml, "1AbCdEfGhIjKlMnOp")
        assertTrue(confirmResult is CloudExtractResult.SingleFile)
        val item = (confirmResult as CloudExtractResult.SingleFile).item
        assertEquals("Archive.zip", item.name)
        assertTrue(item.downloadUrl.contains("confirm=t_abc123"))
        assertTrue(item.downloadUrl.contains("uuid=u-999"))

        val folderJson = """
            {"files":[{"id":"f1","name":"video.mp4","size":"2048","mimeType":"video/mp4"}]}
        """.trimIndent()
        val folderResult = extractor.parseFolderListJson(folderJson, "folder1", "tok")
        assertTrue(folderResult is CloudExtractResult.Folder)
        assertEquals(1, (folderResult as CloudExtractResult.Folder).items.size)

        val expiredJson = """{"error":{"code":401,"message":"Invalid Credentials"}}"""
        val expiredResult = extractor.parseFolderListJson(expiredJson, "folder1", "tok")
        assertTrue(expiredResult is CloudExtractResult.AuthExpired)

        val disabledJson = """{"id":"f1","name":"secret.pdf","capabilities":{"canDownload":false}}"""
        val disabledResult = extractor.parseFileMetadataJson(disabledJson, "f1", "tok")
        assertTrue(disabledResult is CloudExtractResult.DownloadDisabled)
    }

    @Test
    fun dropboxNormalizesDirectUrlAndHandlesRestrictions() {
        assertEquals(
            "https://www.dropbox.com/s/abc/file.pdf?dl=1",
            DropboxExtractor.normalizeDirectUrl("https://www.dropbox.com/s/abc/file.pdf?dl=0"),
        )
        assertEquals(
            "https://www.dropbox.com/s/abc/file.pdf?dl=1",
            DropboxExtractor.normalizeDirectUrl("https://www.dropbox.com/s/abc/file.pdf"),
        )
        val extractor = DropboxExtractor()
        val restricted = extractor.parseErrorResponse("""{"error_summary":"shared_link_access_denied/"}""", 403)
        assertTrue(restricted is CloudExtractResult.DownloadDisabled)

        val expired = extractor.parseErrorResponse("""{"error_summary":"expired_access_token/"}""", 401)
        assertTrue(expired is CloudExtractResult.AuthExpired)
    }

    @Test
    fun megaParsesUrlsKeysAndDecryptsCtrVector() {
        val parsedFile = MegaExtractor.parseMegaUrl("https://mega.nz/file/AbCd1234#1234567890")
        assertTrue(parsedFile is MegaParsedUrl.File)
        assertEquals("AbCd1234", (parsedFile as MegaParsedUrl.File).handle)

        val parsedFolder = MegaExtractor.parseMegaUrl("https://mega.nz/folder/Fold999#KeyHere")
        assertTrue(parsedFolder is MegaParsedUrl.Folder)

        val legacyFile = MegaExtractor.parseMegaUrl("https://mega.nz/#!OldId!OldKey")
        assertTrue(legacyFile is MegaParsedUrl.File)

        assertNull(MegaCrypto.parseFileKey("too_short"))

        // Round-trip AES-128-CTR decryption check.
        val key = ByteArray(16) { it.toByte() }
        val iv = ByteArray(16) { (it + 1).toByte() }
        val expected = "AriaBoost MEGA CTR test vector!".toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        }
        val encrypted = cipher.doFinal(expected)
        val decrypted = MegaCrypto.decryptAes128Ctr(encrypted, key, iv)
        assertArrayEquals(expected, decrypted)

        // Round-trip attribute decryption check.
        val attrPlain = """MEGA{"n":"hello.zip"}""".toByteArray(Charsets.UTF_8)
        val paddedLen = ((attrPlain.size + 15) / 16) * 16
        val padded = attrPlain.copyOf(paddedLen)
        val cbc = Cipher.getInstance("AES/CBC/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(ByteArray(16)))
        }
        val attrEncoded = MegaCrypto.base64UrlEncode(cbc.doFinal(padded))
        val attrDecoded = MegaCrypto.decryptAttributes(attrEncoded, key)
        assertEquals("""{"n":"hello.zip"}""", attrDecoded)
    }

    @Test
    fun socialPostExtractorNormalizesAndSanitizesFilenames() {
        val html = """
            <html><head>
              <meta property="og:title" content="Cool Video: Part 1/2?" />
              <meta property="og:image" content="https://cdn.example.com/thumb.jpg" />
            </head><body>
              <script>{"browser_native_hd_url":"https:\/\/video.fbcdn.net\/hd\/clip.mp4?token=1&amp;x=2","display_url":"https:\/\/cdn.example.com\/photo.jpg"}</script>
            </body></html>
        """.trimIndent()
        val items = SocialPostExtractor.extractFromHtml(html, "https://www.facebook.com/watch/?v=123")
        assertEquals(2, items.size)
        assertTrue(items.any { it.isVideo && it.qualityLabel == "HD" && it.url.contains("video.fbcdn.net") })
        assertTrue(items.any { !it.isVideo && it.url.contains("photo.jpg") })

        val sanitized = SocialPostExtractor.resolveFileName(items.first { it.isVideo }, useTitleAsFilename = true)
        assertTrue(sanitized.endsWith(".mp4"))
        assertTrue(!sanitized.contains("/"))
        assertTrue(!sanitized.contains("?"))
        assertTrue(!sanitized.contains(":"))
    }
}
