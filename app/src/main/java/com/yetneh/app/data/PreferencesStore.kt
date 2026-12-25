package com.yetneh.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.yetneh.app.model.AppLanguageMode
import com.yetneh.app.model.MapThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "yetneh_prefs")

data class SavedPrefs(
    val isSignedIn: Boolean = false,
    val userEmail: String = "",
    val authProvider: String = "",
    val myName: String = "You",
    val isGhostMode: Boolean = false,
    val ghostExpiresAtMillis: Long? = null,
    val fuzzyLocationEnabled: Boolean = false,
    val mutualGhostRule: Boolean = true,
    val hiddenFromFriendIds: Set<String> = emptySet(),
    val arrivalAlertFriendIds: Set<String> = emptySet(),
    val lastSeenMessageAtMillis: Long = 0L,
    val myStatus: String = "Free for coffee",
    val myStatusEmoji: String = "☕",
    val groupName: String = "Weekend Crew",
    val inviteCode: String = "YET-429",
    val onboardingDismissed: Boolean = false,
    val mapThemeMode: MapThemeMode = MapThemeMode.AUTO,
    val languageMode: AppLanguageMode = AppLanguageMode.MIX,
    val notifyPings: Boolean = true,
    val notifyChat: Boolean = true,
    val notifyArrival: Boolean = true,
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val AUTH_PROVIDER = stringPreferencesKey("auth_provider")
        val MY_NAME = stringPreferencesKey("my_name")
        val GHOST_MODE = booleanPreferencesKey("ghost_mode")
        val GHOST_EXPIRES = longPreferencesKey("ghost_expires")
        val FUZZY_LOCATION = booleanPreferencesKey("fuzzy_location")
        val MUTUAL_GHOST = booleanPreferencesKey("mutual_ghost")
        val HIDDEN_FRIENDS = stringSetPreferencesKey("hidden_friends")
        val ARRIVAL_ALERTS = stringSetPreferencesKey("arrival_alerts")
        val LAST_SEEN_MESSAGE = longPreferencesKey("last_seen_message")
        val MY_STATUS = stringPreferencesKey("my_status")
        val MY_STATUS_EMOJI = stringPreferencesKey("my_status_emoji")
        val GROUP_NAME = stringPreferencesKey("group_name")
        val INVITE_CODE = stringPreferencesKey("invite_code")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val MAP_THEME = stringPreferencesKey("map_theme")
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val NOTIFY_PINGS = booleanPreferencesKey("notify_pings")
        val NOTIFY_CHAT = booleanPreferencesKey("notify_chat")
        val NOTIFY_ARRIVAL = booleanPreferencesKey("notify_arrival")
    }

    val prefsFlow: Flow<SavedPrefs> = context.dataStore.data.map { prefs ->
        val rawGhostExpiry = prefs[Keys.GHOST_EXPIRES] ?: 0L
        SavedPrefs(
            isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            authProvider = prefs[Keys.AUTH_PROVIDER] ?: "",
            myName = prefs[Keys.MY_NAME] ?: "You",
            isGhostMode = prefs[Keys.GHOST_MODE] ?: false,
            ghostExpiresAtMillis = rawGhostExpiry.takeIf { it > 0L },
            fuzzyLocationEnabled = prefs[Keys.FUZZY_LOCATION] ?: false,
            mutualGhostRule = prefs[Keys.MUTUAL_GHOST] ?: true,
            hiddenFromFriendIds = prefs[Keys.HIDDEN_FRIENDS] ?: emptySet(),
            arrivalAlertFriendIds = prefs[Keys.ARRIVAL_ALERTS] ?: emptySet(),
            lastSeenMessageAtMillis = prefs[Keys.LAST_SEEN_MESSAGE] ?: 0L,
            myStatus = prefs[Keys.MY_STATUS] ?: "Free for coffee",
            myStatusEmoji = prefs[Keys.MY_STATUS_EMOJI] ?: "☕",
            groupName = prefs[Keys.GROUP_NAME] ?: "Weekend Crew",
            inviteCode = prefs[Keys.INVITE_CODE] ?: "YET-429",
            onboardingDismissed = prefs[Keys.ONBOARDING_DONE] ?: false,
            mapThemeMode = runCatching {
                MapThemeMode.valueOf(prefs[Keys.MAP_THEME] ?: MapThemeMode.AUTO.name)
            }.getOrDefault(MapThemeMode.AUTO),
            languageMode = runCatching {
                AppLanguageMode.valueOf(prefs[Keys.LANGUAGE_MODE] ?: AppLanguageMode.MIX.name)
            }.getOrDefault(AppLanguageMode.MIX),
            notifyPings = prefs[Keys.NOTIFY_PINGS] ?: true,
            notifyChat = prefs[Keys.NOTIFY_CHAT] ?: true,
            notifyArrival = prefs[Keys.NOTIFY_ARRIVAL] ?: true,
        )
    }

    suspend fun saveSession(signedIn: Boolean, name: String, email: String, provider: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_SIGNED_IN] = signedIn
            prefs[Keys.MY_NAME] = name
            prefs[Keys.USER_EMAIL] = email
            prefs[Keys.AUTH_PROVIDER] = provider
        }
    }

    suspend fun saveProfileName(name: String) {
        context.dataStore.edit { it[Keys.MY_NAME] = name }
    }

    suspend fun saveGhostSettings(
        isGhostMode: Boolean,
        ghostExpiresAtMillis: Long?,
        fuzzyLocationEnabled: Boolean,
        mutualGhostRule: Boolean,
        hiddenFromFriendIds: Set<String>,
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GHOST_MODE] = isGhostMode
            prefs[Keys.GHOST_EXPIRES] = ghostExpiresAtMillis ?: 0L
            prefs[Keys.FUZZY_LOCATION] = fuzzyLocationEnabled
            prefs[Keys.MUTUAL_GHOST] = mutualGhostRule
            prefs[Keys.HIDDEN_FRIENDS] = hiddenFromFriendIds
        }
    }

    suspend fun saveArrivalAlerts(friendIds: Set<String>) {
        context.dataStore.edit { it[Keys.ARRIVAL_ALERTS] = friendIds }
    }

    suspend fun saveLastSeenMessage(timestampMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_SEEN_MESSAGE] = timestampMillis }
    }

    suspend fun saveStatus(status: String, emoji: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MY_STATUS] = status
            prefs[Keys.MY_STATUS_EMOJI] = emoji
        }
    }

    suspend fun saveGroup(name: String, inviteCode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GROUP_NAME] = name
            prefs[Keys.INVITE_CODE] = inviteCode
        }
    }

    suspend fun saveAppearance(mapTheme: MapThemeMode, language: AppLanguageMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAP_THEME] = mapTheme.name
            prefs[Keys.LANGUAGE_MODE] = language.name
        }
    }

    suspend fun saveNotifications(pings: Boolean, chat: Boolean, arrival: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFY_PINGS] = pings
            prefs[Keys.NOTIFY_CHAT] = chat
            prefs[Keys.NOTIFY_ARRIVAL] = arrival
        }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = dismissed
        }
    }
}
