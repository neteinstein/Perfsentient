package org.neteinstein.perfsentient.core.domain.analysis.detector

import org.neteinstein.perfsentient.core.domain.analysis.AnalysisInput
import org.neteinstein.perfsentient.core.domain.analysis.BehaviorDetector
import org.neteinstein.perfsentient.core.domain.analysis.DetectionThresholds
import org.neteinstein.perfsentient.core.domain.analysis.evidence
import org.neteinstein.perfsentient.core.domain.analysis.finding
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.Finding
import org.neteinstein.perfsentient.core.model.Severity

/**
 * Apps that take a lot of storage (app + data, from StorageStatsManager) but were not opened for
 * [DetectionThresholds.unusedAppMs]. Uninstalling them frees space, which keeps the phone fast
 * (flash storage slows down as it fills up).
 *
 * Only apps with a launcher icon are considered (keyboards, plugins and companion services are
 * never "opened"), only apps installed before the look-back started, and nothing at all without
 * Usage access: then every app would look unused.
 */
class UnusedStorageDetector(private val thresholds: DetectionThresholds) : BehaviorDetector {
    override fun detect(input: AnalysisInput): List<Finding> {
        if (input.lastUsed.isEmpty()) return emptyList()
        val since = input.windowEndMs - thresholds.unusedAppMs
        return input.candidates.mapNotNull { app ->
            if (!app.hasLauncherIcon || app.firstInstallTime > since) return@mapNotNull null
            val lastUsed = input.lastUsed[app.packageName]?.takeIf { it > 0L }
            if (lastUsed != null && lastUsed >= since) return@mapNotNull null
            if (input.foregroundMs(app.packageName) > 0L) return@mapNotNull null
            val severity = when {
                app.storageBytes >= thresholds.unusedStorageMediumBytes -> Severity.MEDIUM
                app.storageBytes >= thresholds.unusedStorageLowBytes -> Severity.LOW
                else -> return@mapNotNull null
            }
            app.finding(BehaviorType.UNUSED_STORAGE, severity, app.storageBytes, listOfNotNull(lastUsed?.let { input.evidence(it) }))
        }
    }
}
