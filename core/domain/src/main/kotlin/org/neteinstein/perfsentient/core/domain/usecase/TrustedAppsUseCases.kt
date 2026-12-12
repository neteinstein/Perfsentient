package org.neteinstein.perfsentient.core.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.neteinstein.perfsentient.core.domain.repository.TrustedAppsRepository
import org.neteinstein.perfsentient.core.model.Allowlist
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.IgnoredBehavior
import org.neteinstein.perfsentient.core.model.TrustedApp

/** The allowlist, sorted by label for display. */
class ObserveTrustedAppsUseCase(private val repository: TrustedAppsRepository) {
    operator fun invoke(): Flow<List<TrustedApp>> = repository.trustedApps.map { apps ->
        apps.sortedWith(compareBy<TrustedApp> { it.label.lowercase() }.thenBy { it.packageName })
    }
}

/** Stops flagging an app: its findings disappear from every report and from the score. */
class TrustAppUseCase(private val repository: TrustedAppsRepository) {
    suspend operator fun invoke(packageName: String, label: String) = repository.trust(TrustedApp(packageName, label))
}

class UntrustAppUseCase(private val repository: TrustedAppsRepository) {
    suspend operator fun invoke(packageName: String) = repository.untrust(packageName)
}

/**
 * Stops reporting one behaviour of one app (e.g. background activity of a music player) while
 * every other behaviour of that app is still reported. Lighter than trusting the whole app.
 */
class IgnoreBehaviorUseCase(private val repository: TrustedAppsRepository) {
    suspend operator fun invoke(packageName: String, label: String, type: BehaviorType) =
        repository.ignore(IgnoredBehavior(packageName, label, type))
}

/** Reports the behaviour again for that app. */
class UnignoreBehaviorUseCase(private val repository: TrustedAppsRepository) {
    suspend operator fun invoke(packageName: String, type: BehaviorType) = repository.unignore(packageName, type)
}

/** Trusted apps and ignored behaviours together, i.e. everything reports must leave out. */
internal fun TrustedAppsRepository.allowlist(): Flow<Allowlist> =
    combine(trustedApps, ignoredBehaviors, ::allowlistOf).distinctUntilChanged()

/** The current [allowlist], read once (no flow operators, so it runs on whatever dispatcher the caller uses). */
internal suspend fun TrustedAppsRepository.currentAllowlist(): Allowlist = allowlistOf(trustedApps.first(), ignoredBehaviors.first())

private fun allowlistOf(apps: List<TrustedApp>, ignored: List<IgnoredBehavior>) =
    Allowlist(apps.mapTo(HashSet()) { it.packageName }, ignored.toSet())
