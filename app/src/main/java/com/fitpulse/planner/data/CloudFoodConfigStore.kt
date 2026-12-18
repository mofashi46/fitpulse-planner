package com.fitpulse.planner.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CloudFoodSettings(
    val baseUrl: String = "",
    val model: String = "",
    val hasApiKey: Boolean = false,
    val enabled: Boolean = false,
    val consentAccepted: Boolean = false,
) {
    val isConfigured: Boolean get() = baseUrl.isNotBlank() && model.isNotBlank() && hasApiKey
    val isReady: Boolean get() = enabled && consentAccepted && isConfigured
}

data class CloudFoodRuntimeConfig(
    val baseUrl: String,
    val endpoint: String,
    val model: String,
    val apiKey: String,
)

/** 云端接口与 API Key 独立于 AppState 保存，API Key 使用 Android Keystore AES-GCM 加密。 */
class CloudFoodConfigStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<CloudFoodSettings> = _settings.asStateFlow()

    fun save(
        baseUrl: String,
        model: String,
        apiKey: String,
        enabled: Boolean,
        consentAccepted: Boolean,
    ): Result<Unit> = runCatching {
        val normalizedUrl = CloudFoodProtocol.normalizeEndpoint(baseUrl)
        val safeModel = model.trim()
        require(safeModel.isNotEmpty()) { "模型名称不能为空" }
        require(safeModel.length <= 120) { "模型名称过长" }
        require(!enabled || consentAccepted) { "启用前请先确认照片上传与费用提示" }
        val keyInput = apiKey.trim()
        val existingBlob = prefs.getString(KEY_CIPHER, null)
        require(keyInput.isNotEmpty() || !existingBlob.isNullOrBlank()) { "首次配置必须填写 API Key" }
        val cipherText = if (keyInput.isNotEmpty()) encryptApiKey(keyInput) else existingBlob
        val saved = prefs.edit()
            .putString(KEY_BASE_URL, normalizedUrl)
            .putString(KEY_MODEL, safeModel)
            .putString(KEY_CIPHER, cipherText)
            .putBoolean(KEY_ENABLED, enabled)
            .putBoolean(KEY_CONSENT, consentAccepted)
            .commit()
        check(saved) { "保存云端识别配置失败，请重试" }
        _settings.value = readSettings()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_CIPHER).putBoolean(KEY_ENABLED, false).commit()
        _settings.value = readSettings()
    }

    fun clear() {
        prefs.edit().clear().commit()
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
        _settings.value = CloudFoodSettings()
    }

    fun runtimeConfig(): CloudFoodRuntimeConfig? {
        val current = _settings.value
        if (!current.isConfigured) return null
        val endpoint = runCatching { CloudFoodProtocol.normalizeEndpoint(current.baseUrl) }.getOrNull() ?: return null
        val key = decryptApiKey(prefs.getString(KEY_CIPHER, null)) ?: return null
        return CloudFoodRuntimeConfig(
            baseUrl = current.baseUrl,
            endpoint = endpoint,
            model = current.model,
            apiKey = key,
        )
    }

    private fun readSettings(): CloudFoodSettings {
        val blob = prefs.getString(KEY_CIPHER, null)
        val storedUrl = prefs.getString(KEY_BASE_URL, "").orEmpty()
        val baseUrl = CloudFoodProtocol.migrateStoredEndpoint(storedUrl)
        if (baseUrl != storedUrl) {
            // 旧版若保存了 platform.deepseek.com，会在不改动 API Key 的前提下原地迁移。
            prefs.edit().putString(KEY_BASE_URL, baseUrl).apply()
        }
        return CloudFoodSettings(
            baseUrl = baseUrl,
            model = prefs.getString(KEY_MODEL, "").orEmpty(),
            hasApiKey = !blob.isNullOrBlank(),
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            consentAccepted = prefs.getBoolean(KEY_CONSENT, false),
        )
    }

    @Synchronized
    private fun encryptApiKey(raw: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(raw.toByteArray(Charsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val body = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$iv:$body"
    }

    @Synchronized
    private fun decryptApiKey(blob: String?): String? {
        if (blob.isNullOrBlank()) return null
        return runCatching {
            val parts = blob.split(':', limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val body = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), Charsets.UTF_8).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "fitpulse_cloud_food_api_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFS_NAME = "fitpulse_cloud_food"
        const val KEY_BASE_URL = "base_url"
        const val KEY_MODEL = "model"
        const val KEY_CIPHER = "api_key_cipher"
        const val KEY_ENABLED = "enabled"
        const val KEY_CONSENT = "consent_accepted"
    }
}
