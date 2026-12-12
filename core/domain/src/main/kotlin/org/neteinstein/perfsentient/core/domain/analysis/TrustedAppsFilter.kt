package org.neteinstein.perfsentient.core.domain.analysis

import org.neteinstein.perfsentient.core.model.Allowlist
import org.neteinstein.perfsentient.core.model.DailyReport

/**
 * Removes the findings of apps the user trusts, and of behaviours the user ignores for an app,
 * and re-scores the day.
 *
 * Reports are stored with every finding and filtered when read. That way trusting an app or
 * ignoring a behaviour, or changing your mind, updates today's report and the 7-day trend at
 * once, without a new analysis.
 */
class TrustedAppsFilter(private val scoreCalculator: HealthScoreCalculator) {
    fun apply(report: DailyReport, trustedPackages: Set<String>): DailyReport = apply(report, Allowlist(trustedPackages))

    fun apply(report: DailyReport, allowlist: Allowlist): DailyReport {
        val (hidden, kept) = report.findings.partition(allowlist::hides)
        if (hidden.isEmpty()) return report
        val (trusted, ignored) = hidden.partition { allowlist.isTrusted(it.packageName) }
        val score = scoreCalculator.score(kept, report.deviceIssues)
        return report.copy(
            score = score,
            verdict = scoreCalculator.verdict(score),
            findings = kept,
            hiddenTrustedApps = trusted.distinctBy { it.packageName }.size,
            hiddenIgnoredFindings = ignored.size,
        )
    }
}
