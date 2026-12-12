// PORT-MANUAL: DataStore yerine KeyValueStore (iOS: NSUserDefaults).
package com.careloop.shared.data

import com.careloop.shared.i18n.LanguageRegistry
import com.careloop.shared.platform.Context
import com.careloop.shared.platform.KeyValueStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

data class LocalAppPrefs(
    val languageCode: String = LanguageRegistry.detectDeviceLanguage().code,
    val followDeviceLocale: Boolean = true,
    val themeMode: String = "system",
    val aiConsentAccepted: Boolean = false
)

class AuthPreferencesRepository(private val context: Context) {
    private val store = KeyValueStore("careloop_prefs")
    private val version = shared

    val prefsFlow: Flow<LocalAppPrefs> = version.map {
        val follow = store.getBoolean("follow_device_locale", true)
        val lang = if (follow) LanguageRegistry.detectDeviceLanguage().code
        else LanguageRegistry.byCode(store.getString("locale_code")).code
        LocalAppPrefs(
            languageCode = lang,
            followDeviceLocale = follow,
            themeMode = store.getString("theme_mode") ?: "system",
            aiConsentAccepted = store.getBoolean("ai_consent_accepted", false)
        )
    }

    suspend fun setLanguage(code: String, followDevice: Boolean) {
        val resolved = if (followDevice) LanguageRegistry.detectDeviceLanguage().code else LanguageRegistry.byCode(code).code
        store.putBoolean("follow_device_locale", followDevice)
        store.putString("locale_code", resolved)
        version.value++
    }

    suspend fun setThemeMode(mode: String) {
        store.putString("theme_mode", mode)
        version.value++
    }

    suspend fun setAiConsentAccepted(accepted: Boolean) {
        store.putBoolean("ai_consent_accepted", accepted)
        version.value++
    }

    private companion object {
        /** Tüm örnekler aynı sürüm sayacını paylaşır; böylece bir ekrandaki değişiklik diğerlerine yansır. */
        val shared = MutableStateFlow(0)
    }
}
