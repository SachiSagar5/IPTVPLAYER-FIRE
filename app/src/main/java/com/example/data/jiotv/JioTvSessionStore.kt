package com.example.data.jiotv

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.jioTvDataStore by preferencesDataStore(name = "streamflix_jiotv_session")

/**
 * Private on-device DataStore for the user's JioTV OTP session tokens.
 * Kept strictly isolated from portable settings backups and wiped completely on sign-out.
 */
class JioTvSessionStore(private val context: Context) {

    private object Keys {
        val MOBILE_NUMBER = stringPreferencesKey("jio_mobile_number")
        val SSO_TOKEN = stringPreferencesKey("jio_sso_token")
        val AUTH_TOKEN = stringPreferencesKey("jio_auth_token")
        val REFRESH_TOKEN = stringPreferencesKey("jio_refresh_token")
        val CRMID = stringPreferencesKey("jio_crmid")
        val UNIQUE_ID = stringPreferencesKey("jio_unique_id")
        val DEVICE_ID = stringPreferencesKey("jio_device_id")
        val SUBSCRIBER_ID = stringPreferencesKey("jio_subscriber_id")
        val USER_NAME = stringPreferencesKey("jio_user_name")
        val LAST_REFRESHED_MS = longPreferencesKey("jio_last_refreshed_ms")
    }

    val sessionFlow: Flow<JioTvSession> = context.jioTvDataStore.data.map { prefs ->
        JioTvSession(
            mobileNumber = prefs[Keys.MOBILE_NUMBER].orEmpty(),
            ssoToken = prefs[Keys.SSO_TOKEN].orEmpty(),
            authToken = prefs[Keys.AUTH_TOKEN].orEmpty(),
            refreshToken = prefs[Keys.REFRESH_TOKEN].orEmpty(),
            crmid = prefs[Keys.CRMID].orEmpty(),
            uniqueId = prefs[Keys.UNIQUE_ID].orEmpty(),
            deviceId = prefs[Keys.DEVICE_ID].orEmpty(),
            subscriberId = prefs[Keys.SUBSCRIBER_ID].orEmpty(),
            userName = prefs[Keys.USER_NAME].orEmpty(),
            lastRefreshedMs = prefs[Keys.LAST_REFRESHED_MS] ?: 0L
        )
    }

    suspend fun getSessionOnce(): JioTvSession = sessionFlow.first()

    suspend fun getOrCreateDeviceId(): String {
        val existing = getSessionOnce().deviceId
        if (existing.isNotBlank()) return existing
        val generated = generateRandomHex(16)
        context.jioTvDataStore.edit { prefs ->
            prefs[Keys.DEVICE_ID] = generated
        }
        return generated
    }

    suspend fun saveSession(session: JioTvSession) {
        context.jioTvDataStore.edit { prefs ->
            prefs[Keys.MOBILE_NUMBER] = session.mobileNumber
            prefs[Keys.SSO_TOKEN] = session.ssoToken
            prefs[Keys.AUTH_TOKEN] = session.authToken
            prefs[Keys.REFRESH_TOKEN] = session.refreshToken
            prefs[Keys.CRMID] = session.crmid
            prefs[Keys.UNIQUE_ID] = session.uniqueId
            prefs[Keys.DEVICE_ID] = session.deviceId.ifBlank { generateRandomHex(16) }
            prefs[Keys.SUBSCRIBER_ID] = session.subscriberId
            prefs[Keys.USER_NAME] = session.userName
            prefs[Keys.LAST_REFRESHED_MS] = session.lastRefreshedMs.takeIf { it > 0L }
                ?: System.currentTimeMillis()
        }
    }

    suspend fun updateAuthToken(newAuthToken: String, newSsoToken: String? = null) {
        context.jioTvDataStore.edit { prefs ->
            if (newAuthToken.isNotBlank()) {
                prefs[Keys.AUTH_TOKEN] = newAuthToken
            }
            if (!newSsoToken.isNullOrBlank()) {
                prefs[Keys.SSO_TOKEN] = newSsoToken
            }
            prefs[Keys.LAST_REFRESHED_MS] = System.currentTimeMillis()
        }
    }

    suspend fun clearSession() {
        context.jioTvDataStore.edit { prefs ->
            prefs.remove(Keys.MOBILE_NUMBER)
            prefs.remove(Keys.SSO_TOKEN)
            prefs.remove(Keys.AUTH_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.CRMID)
            prefs.remove(Keys.UNIQUE_ID)
            prefs.remove(Keys.SUBSCRIBER_ID)
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.LAST_REFRESHED_MS)
        }
    }

    companion object {
        private val secureRandom = SecureRandom()

        fun generateRandomHex(length: Int): String {
            val bytes = ByteArray((length + 1) / 2)
            secureRandom.nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }.take(length)
        }
    }
}
