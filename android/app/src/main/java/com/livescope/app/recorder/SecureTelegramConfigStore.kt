package com.livescope.app.recorder

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** Stores the user-owned Telegram bot token only as AES/GCM ciphertext backed by Android Keystore. */
data class TelegramConfig(val botToken: String, val chatId: String)

@Singleton
class SecureTelegramConfigStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun getConfig(): TelegramConfig? {
        val encryptedToken = preferences.getString(KEY_TOKEN, null) ?: return null
        val token = decrypt(encryptedToken) ?: return null
        val chatId = preferences.getString(KEY_CHAT_ID, null)?.trim().orEmpty()
        return token.takeIf { it.isNotBlank() }?.let { TelegramConfig(it, chatId) }?.takeIf { it.chatId.isNotBlank() }
    }

    fun isConfigured(): Boolean = getConfig() != null

    fun save(botToken: String, chatId: String) {
        require(botToken.isNotBlank()) { "Bot token cannot be empty." }
        require(chatId.isNotBlank()) { "Chat ID cannot be empty." }
        preferences.edit()
            .putString(KEY_TOKEN, encrypt(botToken.trim()))
            .putString(KEY_CHAT_ID, chatId.trim())
            .apply()
    }

    fun clear() {
        preferences.edit().remove(KEY_TOKEN).remove(KEY_CHAT_ID).apply()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        return "${Base64.encodeToString(cipher.iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
    }

    private fun decrypt(value: String): String? = runCatching {
        val parts = value.split(":", limit = 2)
        require(parts.size == 2)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(),
            GCMParameterSpec(GCM_TAG_BITS, Base64.decode(parts[0], Base64.NO_WRAP))
        )
        String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8)
    }.getOrNull()

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        keyGenerator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return keyGenerator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "telegram_backup_secure"
        const val KEY_TOKEN = "encrypted_bot_token"
        const val KEY_CHAT_ID = "chat_id"
        const val KEY_ALIAS = "livescope.telegram.backup.aes"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
    }
}
