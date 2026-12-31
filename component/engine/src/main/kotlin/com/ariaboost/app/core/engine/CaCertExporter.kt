package com.ariaboost.app.component.engine

import android.os.Build
import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.Base64

object CaCertExporter {
    private const val BUNDLE_NAME = "ca-bundle.pem"
    private const val STAMP_NAME = "ca-bundle.stamp"

    fun ensureBundle(baseDir: File): File? {
        baseDir.mkdirs()
        val bundleFile = File(baseDir, BUNDLE_NAME)
        val stampFile = File(baseDir, STAMP_NAME)
        val currentStamp = "${Build.VERSION.SDK_INT}:${Build.VERSION.INCREMENTAL}:${Build.VERSION.SECURITY_PATCH}"

        if (bundleFile.exists() && bundleFile.length() > 1024 &&
            stampFile.exists() && stampFile.readText().trim() == currentStamp
        ) {
            return bundleFile
        }

        return runCatching {
            val keyStore = KeyStore.getInstance("AndroidCAStore").apply { load(null, null) }
            val encoder = Base64.getMimeEncoder(64, "\n".toByteArray(Charsets.US_ASCII))
            val builder = StringBuilder(256 * 1024)
            var certCount = 0

            val aliases = keyStore.aliases()
            while (aliases.hasMoreElements()) {
                val alias = aliases.nextElement()
                val cert = keyStore.getCertificate(alias) as? X509Certificate ?: continue
                builder.append("-----BEGIN CERTIFICATE-----\n")
                builder.append(String(encoder.encode(cert.encoded), Charsets.US_ASCII))
                builder.append("\n-----END CERTIFICATE-----\n")
                certCount++
            }

            if (certCount == 0) return null

            val tempFile = File(baseDir, "$BUNDLE_NAME.tmp")
            tempFile.writeText(builder.toString(), Charsets.US_ASCII)
            tempFile.setReadable(false, false)
            tempFile.setReadable(true, true)
            tempFile.setWritable(false, false)
            tempFile.setWritable(true, true)
            if (bundleFile.exists()) bundleFile.delete()
            tempFile.renameTo(bundleFile)
            stampFile.writeText(currentStamp)
            bundleFile
        }.getOrNull()
    }
}
