package org.neteinstein.perfsentient.core.domain.usecase

import org.neteinstein.perfsentient.core.domain.expected.ExpectedBehaviorCatalog
import org.neteinstein.perfsentient.core.domain.repository.TrustedAppsRepository
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.ExpectedRole
import org.neteinstein.perfsentient.core.model.Finding
import org.neteinstein.perfsentient.core.model.FlaggedApp
import org.neteinstein.perfsentient.core.model.IgnoredBehavior

/** Which of [Finding]s are normal for the well-known app that shows them, keyed by package. */
class SuggestIgnoresUseCase(private val catalog: ExpectedBehaviorCatalog) {
    operator fun invoke(findings: List<Finding>): Map<String, Map<BehaviorType, ExpectedRole>> = catalog.suggestionsFor(findings)
}

/** Ignores every pending suggestion of [FlaggedApp.pendingSuggestions] at once; returns how many. */
class IgnoreSuggestedBehaviorsUseCase(private val repository: TrustedAppsRepository) {
    suspend operator fun invoke(apps: List<FlaggedApp>): Int {
        val toIgnore = apps.flatMap { app -> app.pendingSuggestions.keys.map { IgnoredBehavior(app.packageName, app.appLabel, it) } }
        toIgnore.forEach { repository.ignore(it) }
        return toIgnore.size
    }
}
