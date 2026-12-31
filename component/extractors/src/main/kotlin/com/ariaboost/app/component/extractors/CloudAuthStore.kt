package com.ariaboost.app.component.extractors

import android.content.Context
import com.ariaboost.app.component.downloads.CredentialVault

class CloudAuthStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveGoogleDriveToken(token: String) = putEncrypted(KEY_GDRIVE_TOKEN, token)
    fun getGoogleDriveToken(): String = getDecrypted(KEY_GDRIVE_TOKEN)
    fun clearGoogleDriveToken() = prefs.edit().remove(KEY_GDRIVE_TOKEN).apply()

    fun saveDropboxToken(token: String) = putEncrypted(KEY_DROPBOX_TOKEN, token)
    fun getDropboxToken(): String = getDecrypted(KEY_DROPBOX_TOKEN)
    fun clearDropboxToken() = prefs.edit().remove(KEY_DROPBOX_TOKEN).apply()

    fun saveMegaSession(sessionId: String, masterKeyBase64: String = "", email: String = "") {
        putEncrypted(KEY_MEGA_SESSION, sessionId)
        putEncrypted(KEY_MEGA_MASTER_KEY, masterKeyBase64)
        putEncrypted(KEY_MEGA_EMAIL, email)
    }

    fun getMegaSessionId(): String = getDecrypted(KEY_MEGA_SESSION)
    fun getMegaMasterKeyBase64(): String = getDecrypted(KEY_MEGA_MASTER_KEY)
    fun getMegaEmail(): String = getDecrypted(KEY_MEGA_EMAIL)

    fun clearMegaSession() {
        prefs.edit()
            .remove(KEY_MEGA_SESSION)
            .remove(KEY_MEGA_MASTER_KEY)
            .remove(KEY_MEGA_EMAIL)
            .apply()
    }

    private fun putEncrypted(key: String, plainText: String) {
        if (plainText.isBlank()) {
            prefs.edit().remove(key).apply()
            return
        }
        val encrypted = CredentialVault.encrypt(plainText)
        if (encrypted.isNotEmpty()) {
            prefs.edit().putString(key, encrypted).apply()
        }
    }

    private fun getDecrypted(key: String): String {
        val encoded = prefs.getString(key, null).orEmpty()
        if (encoded.isEmpty()) return ""
        return CredentialVault.decrypt(encoded)
    }

    companion object {
        private const val PREFS_NAME = "ariaboost_cloud_auth_vault"
        private const val KEY_GDRIVE_TOKEN = "gdrive_oauth_token"
        private const val KEY_DROPBOX_TOKEN = "dropbox_access_token"
        private const val KEY_MEGA_SESSION = "mega_session_id"
        private const val KEY_MEGA_MASTER_KEY = "mega_master_key"
        private const val KEY_MEGA_EMAIL = "mega_email"
    }
}
