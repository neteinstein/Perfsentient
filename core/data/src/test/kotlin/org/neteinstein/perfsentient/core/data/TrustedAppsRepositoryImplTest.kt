package org.neteinstein.perfsentient.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.neteinstein.perfsentient.core.data.repository.TrustedAppsRepositoryImpl
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.IgnoredBehavior
import org.neteinstein.perfsentient.core.model.TrustedApp

class TrustedAppsRepositoryImplTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = TestScope(UnconfinedTestDispatcher())
    private val dataStore = PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { tmp.newFile("settings.preferences_pb") }
    private val repository = TrustedAppsRepositoryImpl(dataStore)

    @Test
    fun `allowlist is empty by default`() = scope.runTest {
        assertTrue(repository.trustedApps.first().isEmpty())
    }

    @Test
    fun `apps are trusted once, relabelled and removed`() = scope.runTest {
        repository.trust(TrustedApp("com.chat", "Chat"))
        repository.trust(TrustedApp("com.vpn", "VPN"))
        repository.trust(TrustedApp("com.chat", "Chat Pro"))
        assertEquals(listOf(TrustedApp("com.vpn", "VPN"), TrustedApp("com.chat", "Chat Pro")), repository.trustedApps.first())

        repository.untrust("com.vpn")
        repository.untrust("com.unknown")
        assertEquals(listOf(TrustedApp("com.chat", "Chat Pro")), repository.trustedApps.first())

        repository.untrust("com.chat")
        assertTrue(repository.trustedApps.first().isEmpty())
    }

    @Test
    fun `corrupt stored data reads as an empty allowlist and can be overwritten`() = scope.runTest {
        dataStore.edit { it[stringPreferencesKey("trusted_apps")] = "{not json" }
        assertTrue(repository.trustedApps.first().isEmpty())

        repository.trust(TrustedApp("com.chat", "Chat"))
        assertEquals(listOf(TrustedApp("com.chat", "Chat")), repository.trustedApps.first())
    }

    @Test
    fun `behaviours are ignored per app, relabelled and restored, separately from trusted apps`() = scope.runTest {
        assertTrue(repository.ignoredBehaviors.first().isEmpty())

        repository.ignore(IgnoredBehavior("com.music", "Music", BehaviorType.PERSISTENT_BACKGROUND))
        repository.ignore(IgnoredBehavior("com.music", "Music", BehaviorType.BACKGROUND_DATA))
        repository.ignore(IgnoredBehavior("com.music", "Music Pro", BehaviorType.PERSISTENT_BACKGROUND))
        assertEquals(
            listOf(
                IgnoredBehavior("com.music", "Music", BehaviorType.BACKGROUND_DATA),
                IgnoredBehavior("com.music", "Music Pro", BehaviorType.PERSISTENT_BACKGROUND),
            ),
            repository.ignoredBehaviors.first(),
        )
        assertTrue("ignoring does not trust the app", repository.trustedApps.first().isEmpty())

        repository.unignore("com.music", BehaviorType.BACKGROUND_DATA)
        repository.unignore("com.music", BehaviorType.HEATS_DEVICE)
        assertEquals(listOf(BehaviorType.PERSISTENT_BACKGROUND), repository.ignoredBehaviors.first().map { it.type })

        repository.unignore("com.music", BehaviorType.PERSISTENT_BACKGROUND)
        assertTrue(repository.ignoredBehaviors.first().isEmpty())
    }

    @Test
    fun `corrupt ignored data and unknown behaviours are dropped`() = scope.runTest {
        dataStore.edit { it[stringPreferencesKey("ignored_behaviors")] = "{not json" }
        assertTrue(repository.ignoredBehaviors.first().isEmpty())

        dataStore.edit {
            it[stringPreferencesKey("ignored_behaviors")] =
                """[{"packageName":"a","label":"A","type":"FUTURE_BEHAVIOUR"},{"packageName":"b","label":"B","type":"HEATS_DEVICE"}]"""
        }
        assertEquals(listOf(IgnoredBehavior("b", "B", BehaviorType.HEATS_DEVICE)), repository.ignoredBehaviors.first())
    }
}
