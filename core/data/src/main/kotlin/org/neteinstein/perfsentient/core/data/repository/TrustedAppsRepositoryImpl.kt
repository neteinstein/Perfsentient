package org.neteinstein.perfsentient.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.neteinstein.perfsentient.core.data.mapper.toIgnoredBehaviors
import org.neteinstein.perfsentient.core.data.mapper.toIgnoredBehaviorsJson
import org.neteinstein.perfsentient.core.data.mapper.toTrustedApps
import org.neteinstein.perfsentient.core.data.mapper.toTrustedAppsJson
import org.neteinstein.perfsentient.core.domain.repository.TrustedAppsRepository
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.IgnoredBehavior
import org.neteinstein.perfsentient.core.model.TrustedApp

/** Stores the allowlist and ignored behaviours next to the other user preferences, so they are included in backups. */
class TrustedAppsRepositoryImpl(private val dataStore: DataStore<Preferences>) : TrustedAppsRepository {

    override val trustedApps: Flow<List<TrustedApp>> = dataStore.data
        .map { prefs -> prefs[TRUSTED_APPS].toTrustedApps() }
        .distinctUntilChanged()

    override val ignoredBehaviors: Flow<List<IgnoredBehavior>> = dataStore.data
        .map { prefs -> prefs[IGNORED_BEHAVIORS].toIgnoredBehaviors() }
        .distinctUntilChanged()

    override suspend fun trust(app: TrustedApp) {
        dataStore.edit { prefs ->
            prefs.writeTrusted(prefs[TRUSTED_APPS].toTrustedApps().filterNot { it.packageName == app.packageName } + app)
        }
    }

    override suspend fun untrust(packageName: String) {
        dataStore.edit { prefs ->
            prefs.writeTrusted(prefs[TRUSTED_APPS].toTrustedApps().filterNot { it.packageName == packageName })
        }
    }

    override suspend fun ignore(behavior: IgnoredBehavior) {
        dataStore.edit { prefs ->
            val others = prefs[IGNORED_BEHAVIORS].toIgnoredBehaviors()
                .filterNot { it.packageName == behavior.packageName && it.type == behavior.type }
            prefs.writeIgnored(others + behavior)
        }
    }

    override suspend fun unignore(packageName: String, type: BehaviorType) {
        dataStore.edit { prefs ->
            prefs.writeIgnored(prefs[IGNORED_BEHAVIORS].toIgnoredBehaviors().filterNot { it.packageName == packageName && it.type == type })
        }
    }

    private fun MutablePreferences.writeTrusted(apps: List<TrustedApp>) {
        if (apps.isEmpty()) remove(TRUSTED_APPS) else this[TRUSTED_APPS] = apps.toTrustedAppsJson()
    }

    private fun MutablePreferences.writeIgnored(behaviors: List<IgnoredBehavior>) {
        if (behaviors.isEmpty()) remove(IGNORED_BEHAVIORS) else this[IGNORED_BEHAVIORS] = behaviors.toIgnoredBehaviorsJson()
    }

    private companion object {
        val TRUSTED_APPS = stringPreferencesKey("trusted_apps")
        val IGNORED_BEHAVIORS = stringPreferencesKey("ignored_behaviors")
    }
}
