package org.neteinstein.perfsentient.core.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.neteinstein.perfsentient.core.domain.expected.ExpectedBehaviorCatalog
import org.neteinstein.perfsentient.core.domain.repository.ReportRepository
import org.neteinstein.perfsentient.core.domain.repository.TrustedAppsRepository
import org.neteinstein.perfsentient.core.model.DailyReport
import org.neteinstein.perfsentient.core.model.FlaggedApp
import org.neteinstein.perfsentient.core.model.IgnoredBehavior
import org.neteinstein.perfsentient.core.model.Severity
import org.neteinstein.perfsentient.core.model.TrustedApp

/**
 * Every app flagged in the retained report history, plus every trusted app and every app with an
 * ignored behaviour, so the user can trust, ignore or undo either for any of them. Reads the
 * stored (unfiltered) reports, so trusted apps and ignored behaviours keep their findings.
 *
 * Untrusted apps with findings that still count come first, worst severity first; then untrusted
 * apps whose every behaviour is ignored, then trusted apps, each by name. Behaviours that are normal
 * for a well-known app (an SMS app reading texts) come with a suggestion to ignore them.
 */
class ObserveFlaggedAppsUseCase(
    private val reportRepository: ReportRepository,
    private val trustedAppsRepository: TrustedAppsRepository,
    private val expectedBehaviors: ExpectedBehaviorCatalog = ExpectedBehaviorCatalog(),
) {
    operator fun invoke(days: Int = HISTORY_DAYS): Flow<List<FlaggedApp>> = combine(
        reportRepository.observeHistory(days),
        trustedAppsRepository.trustedApps,
        trustedAppsRepository.ignoredBehaviors,
    ) { reports, trusted, ignored -> merge(reports, trusted, ignored) }

    private fun merge(reports: List<DailyReport>, trusted: List<TrustedApp>, ignored: List<IgnoredBehavior>): List<FlaggedApp> {
        val trustedByPackage = trusted.associateBy { it.packageName }
        val ignoredByPackage = ignored.groupBy({ it.packageName }, { it.type })
        val newestFirst = reports.sortedByDescending { it.date }
        val flagged = newestFirst
            .flatMap { report -> report.findings.map { report.date to it } }
            .groupBy { (_, finding) -> finding.packageName }
            .map { (pkg, entries) ->
                // newest first, so distinctBy keeps the latest finding of each behaviour
                val findings = entries.map { it.second }.distinctBy { it.type }.sortedByDescending { it.severity }
                FlaggedApp(
                    packageName = pkg,
                    appLabel = entries.first().second.appLabel,
                    findings = findings,
                    lastFlagged = entries.first().first,
                    daysFlagged = entries.map { it.first }.distinct().size,
                    isTrusted = pkg in trustedByPackage,
                    ignoredBehaviors = ignoredByPackage[pkg].orEmpty().toSet(),
                    suggestedIgnores = expectedBehaviors.suggestionsFor(findings)[pkg].orEmpty(),
                )
            }
        val known = flagged.mapTo(HashSet()) { it.packageName }
        val labels = ignored.associate { it.packageName to it.label } + trusted.associate { it.packageName to it.label }
        val notFlagged = (trustedByPackage.keys + ignoredByPackage.keys)
            .filterNot { it in known }
            .map { pkg ->
                FlaggedApp(
                    packageName = pkg,
                    appLabel = labels[pkg] ?: pkg,
                    findings = emptyList(),
                    lastFlagged = null,
                    daysFlagged = 0,
                    isTrusted = pkg in trustedByPackage,
                    ignoredBehaviors = ignoredByPackage[pkg].orEmpty().toSet(),
                )
            }
        return (flagged + notFlagged).sortedWith(
            compareBy<FlaggedApp> { it.isTrusted }
                .thenBy { it.worstSeverity == null }
                .thenByDescending { it.worstSeverity ?: Severity.LOW }
                .thenBy { it.appLabel.lowercase() }
                .thenBy { it.packageName },
        )
    }

    private companion object {
        const val HISTORY_DAYS = 30
    }
}
