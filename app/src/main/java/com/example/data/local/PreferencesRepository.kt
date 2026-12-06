package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ControllerMode
import com.example.data.model.ControllerModel
import com.example.data.model.WifiCompanionProtocol
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playTogetherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "playtogether_prefs"
)

data class AppUserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.DARK_NEON,
    val hapticsEnabled: Boolean = true,
    val autoReconnect: Boolean = true,
    val lockLandscapeInController: Boolean = true,
    val preferredPlayerSlot: Int = 1,
    val onboardingCompleted: Boolean = false,
    val lastCompanionHost: String = "",
    val lastCompanionPort: Int = 9090,
    val lastCompanionProtocol: WifiCompanionProtocol = WifiCompanionProtocol.WEBSOCKET_JSON,
    val lastTvRemoteHost: String = "",
    val controllerMode: ControllerMode = ControllerMode.DUAL_STICK,
    val controllerModel: ControllerModel = ControllerModel.PLAYTOGETHER_NEON
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val LOCK_LANDSCAPE = booleanPreferencesKey("lock_landscape_controller")
        val PREFERRED_SLOT = intPreferencesKey("preferred_player_slot")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LAST_COMPANION_HOST = stringPreferencesKey("last_companion_host")
        val LAST_COMPANION_PORT = intPreferencesKey("last_companion_port")
        val LAST_COMPANION_PROTOCOL = stringPreferencesKey("last_companion_protocol")
        val LAST_TV_REMOTE_HOST = stringPreferencesKey("last_tv_remote_host")
        val CONTROLLER_MODE = stringPreferencesKey("controller_mode")
        val CONTROLLER_MODEL = stringPreferencesKey("controller_model")
    }

    val preferencesFlow: Flow<AppUserPreferences> = context.playTogetherDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            AppThemeMode.entries.firstOrNull { it.name == name }
        } ?: AppThemeMode.DARK_NEON
        val protocol = prefs[Keys.LAST_COMPANION_PROTOCOL]?.let { name ->
            WifiCompanionProtocol.entries.firstOrNull { it.name == name }
        } ?: WifiCompanionProtocol.WEBSOCKET_JSON
        val controllerMode = prefs[Keys.CONTROLLER_MODE]?.let { name ->
            ControllerMode.entries.firstOrNull { it.name == name }
        } ?: ControllerMode.DUAL_STICK
        val controllerModel = prefs[Keys.CONTROLLER_MODEL]?.let { name ->
            ControllerModel.entries.firstOrNull { it.name == name }
        } ?: ControllerModel.PLAYTOGETHER_NEON

        AppUserPreferences(
            themeMode = theme,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            lockLandscapeInController = prefs[Keys.LOCK_LANDSCAPE] ?: true,
            preferredPlayerSlot = (prefs[Keys.PREFERRED_SLOT] ?: 1).coerceIn(1, 4),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            lastCompanionHost = prefs[Keys.LAST_COMPANION_HOST] ?: "",
            lastCompanionPort = prefs[Keys.LAST_COMPANION_PORT] ?: 9090,
            lastCompanionProtocol = protocol,
            lastTvRemoteHost = prefs[Keys.LAST_TV_REMOTE_HOST] ?: "",
            controllerMode = controllerMode,
            controllerModel = controllerModel
        )
    }

    suspend fun setControllerMode(mode: ControllerMode) {
        context.playTogetherDataStore.edit { it[Keys.CONTROLLER_MODE] = mode.name }
    }

    suspend fun setControllerModel(model: ControllerModel) {
        context.playTogetherDataStore.edit { it[Keys.CONTROLLER_MODEL] = model.name }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.playTogetherDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.playTogetherDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.playTogetherDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setLockLandscapeInController(locked: Boolean) {
        context.playTogetherDataStore.edit { it[Keys.LOCK_LANDSCAPE] = locked }
    }

    suspend fun setPreferredPlayerSlot(slot: Int) {
        context.playTogetherDataStore.edit { it[Keys.PREFERRED_SLOT] = slot.coerceIn(1, 4) }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.playTogetherDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun saveCompanionEndpoint(host: String, port: Int, protocol: WifiCompanionProtocol) {
        context.playTogetherDataStore.edit {
            it[Keys.LAST_COMPANION_HOST] = host
            it[Keys.LAST_COMPANION_PORT] = port
            it[Keys.LAST_COMPANION_PROTOCOL] = protocol.name
        }
    }

    suspend fun saveLastTvRemoteHost(host: String) {
        context.playTogetherDataStore.edit { it[Keys.LAST_TV_REMOTE_HOST] = host }
    }
}
