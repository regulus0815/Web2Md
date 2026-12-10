package com.web2md.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.web2md.app.BuildConfig
import com.web2md.app.domain.model.AppSettings
import com.web2md.app.domain.model.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "web2md_settings")

class SecureSettingsRepository(
    private val context: Context
) {
    private object Keys {
        val NAVER_CLIENT_ID = stringPreferencesKey("enc_naver_client_id")
        val NAVER_CLIENT_SECRET = stringPreferencesKey("enc_naver_client_secret")
        val GOOGLE_API_KEY = stringPreferencesKey("enc_google_api_key")
        val GOOGLE_CSE_ID = stringPreferencesKey("enc_google_cse_id")
        val DEFAULT_ENGINE = stringPreferencesKey("default_engine")
        val SAF_TREE_URI = stringPreferencesKey("saf_tree_uri")
        val DEFAULT_TAGS = stringPreferencesKey("default_tags")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            naverClientId = decryptOrFallback(prefs, Keys.NAVER_CLIENT_ID, BuildConfig.DEFAULT_NAVER_CLIENT_ID),
            naverClientSecret = decryptOrFallback(prefs, Keys.NAVER_CLIENT_SECRET, BuildConfig.DEFAULT_NAVER_CLIENT_SECRET),
            googleApiKey = decryptOrFallback(prefs, Keys.GOOGLE_API_KEY, BuildConfig.DEFAULT_GOOGLE_API_KEY),
            googleCseId = decryptOrFallback(prefs, Keys.GOOGLE_CSE_ID, BuildConfig.DEFAULT_GOOGLE_CSE_ID),
            defaultEngine = prefs[Keys.DEFAULT_ENGINE]?.let {
                runCatching { SearchEngine.valueOf(it) }.getOrNull()
            } ?: SearchEngine.NAVER,
            safTreeUri = prefs[Keys.SAF_TREE_URI]?.takeIf { it.isNotBlank() },
            defaultTags = prefs[Keys.DEFAULT_TAGS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: listOf("webclip")
        )
    }

    private fun decryptOrFallback(
        prefs: Preferences,
        key: Preferences.Key<String>,
        buildConfigDefault: String
    ): String {
        val stored = prefs[key]
        if (!stored.isNullOrBlank()) {
            val decrypted = KeystoreCipher.decrypt(stored)
            if (decrypted.isNotBlank()) return decrypted
        }
        return buildConfigDefault
    }

    suspend fun saveApiKeys(
        naverClientId: String,
        naverClientSecret: String,
        googleApiKey: String,
        googleCseId: String
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.NAVER_CLIENT_ID] = KeystoreCipher.encrypt(naverClientId.trim())
            prefs[Keys.NAVER_CLIENT_SECRET] = KeystoreCipher.encrypt(naverClientSecret.trim())
            prefs[Keys.GOOGLE_API_KEY] = KeystoreCipher.encrypt(googleApiKey.trim())
            prefs[Keys.GOOGLE_CSE_ID] = KeystoreCipher.encrypt(googleCseId.trim())
        }
    }

    suspend fun saveSafTreeUri(uriString: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SAF_TREE_URI] = uriString
        }
    }

    suspend fun saveDefaultEngine(engine: SearchEngine) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ENGINE] = engine.name
        }
    }

    suspend fun saveDefaultTags(tagsRaw: String) {
        val normalized = tagsRaw.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(",")
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_TAGS] = normalized
        }
    }
}
