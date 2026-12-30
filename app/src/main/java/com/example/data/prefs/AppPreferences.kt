package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import com.example.data.model.WhatsAppVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.statusKuDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "statusku_preferences"
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val waTreeUri: String? = null,
    val waBusinessTreeUri: String? = null,
    val activeVariant: WhatsAppVariant = WhatsAppVariant.STANDARD
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WA_TREE_URI = stringPreferencesKey("wa_tree_uri")
        val WA_BUSINESS_TREE_URI = stringPreferencesKey("wa_business_tree_uri")
        val ACTIVE_VARIANT = stringPreferencesKey("active_variant")
    }

    val settings: Flow<AppSettings> = context.statusKuDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            waTreeUri = prefs[Keys.WA_TREE_URI],
            waBusinessTreeUri = prefs[Keys.WA_BUSINESS_TREE_URI],
            activeVariant = prefs[Keys.ACTIVE_VARIANT]?.let {
                runCatching { WhatsAppVariant.valueOf(it) }.getOrNull()
            } ?: WhatsAppVariant.STANDARD
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.statusKuDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setWaTreeUri(variant: WhatsAppVariant, uriString: String?) {
        context.statusKuDataStore.edit { prefs ->
            val key = when (variant) {
                WhatsAppVariant.STANDARD -> Keys.WA_TREE_URI
                WhatsAppVariant.BUSINESS -> Keys.WA_BUSINESS_TREE_URI
            }
            if (uriString == null) {
                prefs.remove(key)
            } else {
                prefs[key] = uriString
            }
        }
    }

    suspend fun setActiveVariant(variant: WhatsAppVariant) {
        context.statusKuDataStore.edit { it[Keys.ACTIVE_VARIANT] = variant.name }
    }
}
