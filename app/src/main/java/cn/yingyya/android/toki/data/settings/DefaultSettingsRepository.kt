package cn.yingyya.android.toki.data.settings

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.yingyya.android.toki.core.security.AppLockTimeout
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "app_preference")

@Singleton
class DefaultSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {
    private companion object {
        val HIDE_CODES = booleanPreferencesKey("hideCodes")
        val ALLOW_SCREENSHOTS = booleanPreferencesKey("allowScreenshots")
        val REQUIRE_UNLOCK = booleanPreferencesKey("requireUnlock")
        val AUTO_LOCK_TIMEOUT_SECONDS = intPreferencesKey("autoLockTimeoutSeconds")
    }

    override val settings: Flow<TokiSettings> = context.settingsDataStore.data.map { preferences ->
        TokiSettings(
            hideCodes = preferences[HIDE_CODES] ?: false,
            allowScreenshots = preferences[ALLOW_SCREENSHOTS] ?: true,
            requireUnlock = preferences[REQUIRE_UNLOCK] ?: false,
            autoLockTimeoutSeconds = AppLockTimeout.coerce(
                preferences[AUTO_LOCK_TIMEOUT_SECONDS] ?: AppLockTimeout.DEFAULT_SECONDS
            ),
        )
    }

    override suspend fun setHideCodes(value: Boolean) {
        update { this[HIDE_CODES] = value }
    }

    override suspend fun setAllowScreenshots(value: Boolean) {
        update { this[ALLOW_SCREENSHOTS] = value }
    }

    override suspend fun setRequireUnlock(value: Boolean) {
        update { this[REQUIRE_UNLOCK] = value }
    }

    override suspend fun setAutoLockTimeoutSeconds(value: Int) {
        update { this[AUTO_LOCK_TIMEOUT_SECONDS] = AppLockTimeout.coerce(value) }
    }

    private suspend fun update(block: MutablePreferences.() -> Unit) {
        context.settingsDataStore.edit(block)
    }
}
