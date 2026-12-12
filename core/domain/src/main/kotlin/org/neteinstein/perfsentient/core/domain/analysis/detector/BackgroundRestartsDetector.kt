package org.neteinstein.perfsentient.core.domain.analysis.detector

import org.neteinstein.perfsentient.core.domain.analysis.AnalysisInput
import org.neteinstein.perfsentient.core.domain.analysis.BehaviorDetector
import org.neteinstein.perfsentient.core.domain.analysis.DetectionThresholds
import org.neteinstein.perfsentient.core.domain.analysis.evidence
import org.neteinstein.perfsentient.core.domain.analysis.finding
import org.neteinstein.perfsentient.core.domain.analysis.severityFor
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.Finding
import org.neteinstein.perfsentient.core.model.Severity
import org.neteinstein.perfsentient.core.model.UsageEventType

/**
 * An app the user barely opens that keeps starting foreground services: each start wakes the CPU
 * and often the radio, so dozens a day drain the battery even when every run is short (which
 * [PersistentBackgroundDetector], looking at total service time, misses).
 *
 * When the system itself put the app in the "rare" or "restricted" App Standby bucket, the user
 * clearly does not use it, so a medium finding is raised to high.
 */
class BackgroundRestartsDetector(private val thresholds: DetectionThresholds) : BehaviorDetector {
    override fun detect(input: AnalysisInput): List<Finding> {
        val starts = input.events
            .filter { it.type == UsageEventType.FOREGROUND_SERVICE_START }
            .groupBy({ it.packageName }, { it.timestamp })
        return starts.mapNotNull { (pkg, times) ->
            val app = input.candidate(pkg) ?: return@mapNotNull null
            if (input.launchCount(pkg) > thresholds.rarelyUsedLaunches) return@mapNotNull null
            if (input.foregroundMs(pkg) >= thresholds.rarelyUsedForegroundMs) return@mapNotNull null
            val severity = severityFor(times.size, thresholds.backgroundRestartsMediumCount, thresholds.backgroundRestartsHighCount)
                ?: return@mapNotNull null
            val escalated = if (input.standbyBucket(pkg)?.isRarelyUsed == true) Severity.HIGH else severity
            app.finding(BehaviorType.BACKGROUND_RESTARTS, escalated, times.size.toLong(), times.map { input.evidence(it) })
        }
    }
}
