package com.quicklauncher.oxygen.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "quick_launcher_prefs")

enum class LauncherMode { CUSTOM, RECENT }

data class RecentAppRecord(
    val packageName: String,
    val timestamp: Long
)

data class LauncherSettings(
    val enabled: Boolean = true,
    val recentOnTop: Boolean = true,
    val mode: LauncherMode = LauncherMode.CUSTOM,
    val customPackages: List<String> = emptyList(),
    val recentApps: List<RecentAppRecord> = emptyList(),
    val arcRadiusDp: Int = 124
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val RECENT_ON_TOP = booleanPreferencesKey("recent_on_top")
        val MODE = stringPreferencesKey("mode")
        val CUSTOM_PACKAGES = stringPreferencesKey("custom_packages")
        val RECENT_APPS = stringPreferencesKey("recent_apps")
        val ARC_RADIUS_DP = intPreferencesKey("arc_radius_dp")
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val mode = if (prefs[Keys.MODE] == LauncherMode.RECENT.name) {
            LauncherMode.RECENT
        } else {
            LauncherMode.CUSTOM
        }
        val custom = prefs[Keys.CUSTOM_PACKAGES]
            ?.split("|")
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(5)
            ?: emptyList()
        val recent = prefs[Keys.RECENT_APPS]
            ?.split("|")
            ?.mapNotNull { entry ->
                val parts = entry.split(",")
                if (parts.size == 2) {
                    val ts = parts[1].toLongOrNull() ?: return@mapNotNull null
                    RecentAppRecord(parts[0], ts)
                } else null
            }
            ?.sortedByDescending { it.timestamp }
            ?.distinctBy { it.packageName }
            ?.take(5)
            ?: emptyList()

        LauncherSettings(
            enabled = prefs[Keys.ENABLED] ?: true,
            recentOnTop = prefs[Keys.RECENT_ON_TOP] ?: true,
            mode = mode,
            customPackages = custom,
            recentApps = recent,
            arcRadiusDp = prefs[Keys.ARC_RADIUS_DP] ?: 124
        )
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLED] = enabled }
    }

    suspend fun setRecentOnTop(recentOnTop: Boolean) {
        context.dataStore.edit { it[Keys.RECENT_ON_TOP] = recentOnTop }
    }

    suspend fun setMode(mode: LauncherMode) {
        context.dataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setArcRadiusDp(radiusDp: Int) {
        context.dataStore.edit { it[Keys.ARC_RADIUS_DP] = radiusDp.coerceIn(96, 160) }
    }

    suspend fun toggleCustomPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_PACKAGES]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?.toMutableList()
                ?: mutableListOf()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else if (current.size < 5) {
                current.add(packageName)
            }
            prefs[Keys.CUSTOM_PACKAGES] = current.joinToString("|")
        }
    }

    suspend fun recordRecentNotification(packageName: String, timestamp: Long) {
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.RECENT_APPS]
                ?.split("|")
                ?.mapNotNull { entry ->
                    val parts = entry.split(",")
                    if (parts.size == 2) {
                        val ts = parts[1].toLongOrNull() ?: return@mapNotNull null
                        RecentAppRecord(parts[0], ts)
                    } else null
                }
                ?.filterNot { it.packageName == packageName }
                ?: emptyList()

            val updated = (listOf(RecentAppRecord(packageName, timestamp)) + existing)
                .sortedByDescending { it.timestamp }
                .take(5)

            prefs[Keys.RECENT_APPS] = updated.joinToString("|") { "${it.packageName},${it.timestamp}" }
        }
    }

    suspend fun clearRecentNotifications() {
        context.dataStore.edit { it[Keys.RECENT_APPS] = "" }
    }
}
