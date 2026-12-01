package com.example.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureTokenStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun saveGitHubToken(token: String) {
        if (token.isBlank()) {
            clearGitHubToken()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(token.trim().toByteArray(StandardCharsets.UTF_8))
        prefs.edit()
            .putString(KEY_TOKEN_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(KEY_TOKEN_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .apply()
    }

    fun getGitHubToken(): String? {
        val cipherText = prefs.getString(KEY_TOKEN_CIPHER, null) ?: return null
        val ivText = prefs.getString(KEY_TOKEN_IV, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.decode(ivText, Base64.NO_WRAP)
            val encrypted = Base64.decode(cipherText, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun saveGitHubUser(username: String, avatarUrl: String?) {
        prefs.edit()
            .putString(KEY_GITHUB_USER, username)
            .putString(KEY_GITHUB_AVATAR, avatarUrl ?: "")
            .apply()
    }

    fun getGitHubUser(): String? = prefs.getString(KEY_GITHUB_USER, null)?.takeIf { it.isNotBlank() }

    fun getGitHubAvatar(): String? = prefs.getString(KEY_GITHUB_AVATAR, null)?.takeIf { it.isNotBlank() }

    fun clearGitHubToken() {
        prefs.edit()
            .remove(KEY_TOKEN_CIPHER)
            .remove(KEY_TOKEN_IV)
            .remove(KEY_GITHUB_USER)
            .remove(KEY_GITHUB_AVATAR)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "vikku_secure_tokens"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "vikku_github_pat_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_TOKEN_CIPHER = "gh_token_cipher"
        private const val KEY_TOKEN_IV = "gh_token_iv"
        private const val KEY_GITHUB_USER = "gh_username"
        private const val KEY_GITHUB_AVATAR = "gh_avatar"
    }
}
