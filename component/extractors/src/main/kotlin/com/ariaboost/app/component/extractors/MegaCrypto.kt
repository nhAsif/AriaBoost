package com.ariaboost.app.component.extractors

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class MegaKeyMaterial(
    val aesKey: ByteArray,
    val iv: ByteArray,
    val metaMac: ByteArray,
) {
    val aesKeyBase64: String get() = Base64.getEncoder().encodeToString(aesKey)
    val ivBase64: String get() = Base64.getEncoder().encodeToString(iv)
}

object MegaCrypto {

    fun base64UrlDecode(input: String): ByteArray {
        val cleaned = input.trim().replace("\n", "").replace("\r", "")
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return Base64.getUrlDecoder().decode(padded)
    }

    fun base64UrlEncode(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    fun parseFileKey(rawKeyBase64Url: String): MegaKeyMaterial? {
        val raw = runCatching { base64UrlDecode(rawKeyBase64Url) }.getOrNull() ?: return null
        if (raw.size != 32) return null
        val aesKey = ByteArray(16)
        for (i in 0 until 16) {
            aesKey[i] = (raw[i].toInt() xor raw[i + 16].toInt()).toByte()
        }
        val iv = ByteArray(16)
        System.arraycopy(raw, 16, iv, 0, 8)
        val metaMac = raw.copyOfRange(24, 32)
        return MegaKeyMaterial(aesKey = aesKey, iv = iv, metaMac = metaMac)
    }

    fun parseFolderKey(rawKeyBase64Url: String): ByteArray? {
        val raw = runCatching { base64UrlDecode(rawKeyBase64Url) }.getOrNull() ?: return null
        return if (raw.size == 16) raw else null
    }

    fun decryptAttributes(encodedAttrBase64Url: String, aesKey: ByteArray): String? {
        if (aesKey.size != 16 || encodedAttrBase64Url.isBlank()) return null
        return runCatching {
            val cipherBytes = base64UrlDecode(encodedAttrBase64Url)
            if (cipherBytes.isEmpty() || cipherBytes.size % 16 != 0) return null
            val cipher = Cipher.getInstance("AES/CBC/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(aesKey, "AES"),
                IvParameterSpec(ByteArray(16)),
            )
            val plain = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
                .trimEnd('\u0000')
            if (plain.startsWith("MEGA")) plain.removePrefix("MEGA") else null
        }.getOrNull()
    }

    fun decryptAes128CbcNoPadding(cipherBytes: ByteArray, aesKey: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(aesKey, "AES"),
            IvParameterSpec(ByteArray(16)),
        )
        return cipher.doFinal(cipherBytes)
    }

    fun decryptAes128Ctr(cipherBytes: ByteArray, aesKey: ByteArray, iv16: ByteArray): ByteArray {
        require(aesKey.size == 16) { "MEGA AES key must be 16 bytes" }
        require(iv16.size == 16) { "MEGA CTR IV must be 16 bytes" }
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(aesKey, "AES"),
            IvParameterSpec(iv16),
        )
        return cipher.doFinal(cipherBytes)
    }
}
