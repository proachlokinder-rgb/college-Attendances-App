package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class PortalCredentials(
    val loginUrl: String,
    val attendanceUrl: String = "",
    val studentId: String,
    val password: String,
)

interface CredentialCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherPayload: String): String?
}

class AndroidKeyStoreCipher(
    private val keyAlias: String = KEY_ALIAS,
) : CredentialCipher {

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    override fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    override fun decrypt(cipherPayload: String): String? {
        return try {
            val combined = Base64.decode(cipherPayload, Base64.NO_WRAP)
            if (combined.size < 14) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val encrypted = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "attend75_portal_credentials_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

class PortalCredentialVault(
    context: Context,
    private val cipher: CredentialCipher = AndroidKeyStoreCipher(),
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun saveCredentials(credentials: PortalCredentials) {
        val json = JSONObject().apply {
            put("loginUrl", credentials.loginUrl.trim())
            put("attendanceUrl", credentials.attendanceUrl.trim())
            put("studentId", credentials.studentId.trim())
            put("password", credentials.password)
        }.toString()
        val encrypted = cipher.encrypt(json)
        prefs.edit().putString(KEY_ENCRYPTED_BUNDLE, encrypted).apply()
    }

    fun loadCredentials(): PortalCredentials? {
        val encrypted = prefs.getString(KEY_ENCRYPTED_BUNDLE, null) ?: return null
        val decrypted = cipher.decrypt(encrypted) ?: return null
        return try {
            val obj = JSONObject(decrypted)
            val loginUrl = obj.optString("loginUrl").trim()
            val studentId = obj.optString("studentId").trim()
            val password = obj.optString("password")
            if (loginUrl.isBlank() || studentId.isBlank() || password.isBlank()) {
                null
            } else {
                PortalCredentials(
                    loginUrl = loginUrl,
                    attendanceUrl = obj.optString("attendanceUrl").trim(),
                    studentId = studentId,
                    password = password,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun hasCredentials(): Boolean = loadCredentials() != null

    fun clearCredentials() {
        prefs.edit().remove(KEY_ENCRYPTED_BUNDLE).apply()
    }

    companion object {
        private const val PREFS_NAME = "attend75_secure_vault"
        private const val KEY_ENCRYPTED_BUNDLE = "encrypted_portal_bundle"
    }
}
