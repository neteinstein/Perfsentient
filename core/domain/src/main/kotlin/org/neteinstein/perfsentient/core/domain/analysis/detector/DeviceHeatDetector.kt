package org.neteinstein.perfsentient.core.domain.analysis.detector

import org.neteinstein.perfsentient.core.domain.analysis.AnalysisInput
import org.neteinstein.perfsentient.core.domain.analysis.BehaviorDetector
import org.neteinstein.perfsentient.core.domain.analysis.DetectionThresholds
import org.neteinstein.perfsentient.core.domain.analysis.ForegroundServiceIntervals
import org.neteinstein.perfsentient.core.domain.analysis.ForegroundSessions
import org.neteinstein.perfsentient.core.domain.analysis.TimeRange
import org.neteinstein.perfsentient.core.domain.analysis.evidence
import org.neteinstein.perfsentient.core.domain.analysis.finding
import org.neteinstein.perfsentient.core.domain.analysis.minus
import org.neteinstein.perfsentient.core.domain.analysis.overlapMs
import org.neteinstein.perfsentient.core.domain.analysis.severityFor
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.Finding
import org.neteinstein.perfsentient.core.model.Severity

/**
 * Matches hot-battery periods (from the vitals sampler) with what was running at the time.
 *
 * Android does not say which app heats the phone, but the sampler records the battery
 * temperature every 15 minutes. Every interval between two samples on battery where either sample
 * reached [DetectionThresholds.hotBatteryC] counts as hot, and each app running during it (on
 * screen, or a foreground service while off screen) is credited the overlap. Intervals while
 * charging are skipped: charging heats the battery by itself.
 *
 * Running off screen while hot is the misbehaviour (medium/high). Being on screen while hot is
 * usually the user's choice (a game, navigation, video), so it is only reported as low.
 */
class DeviceHeatDetector(private val thresholds: DetectionThresholds) : BehaviorDetector {
    override fun detect(input: AnalysisInput): List<Finding> {
        val hot = hotIntervals(input)
        if (hot.isEmpty()) return emptyList()

        val systemPackages = input.context.launcherPackages + input.context.systemUiPackages
        val foreground = ForegroundSessions
            .build(input.events, input.context.systemUiPackages, thresholds.unlockPopupWindowMs, openUntilMs = input.windowEndMs)
            .groupBy({ it.packageName }, { TimeRange(it.startMs, it.endMs) })
        val serviceOnly = ForegroundServiceIntervals.build(input.events, input.windowStartMs, input.windowEndMs)
            .mapValues { (pkg, ranges) -> ranges.minus(foreground[pkg].orEmpty()) }

        return (foreground.keys + serviceOnly.keys)
            .filter { it !in systemPackages }
            .mapNotNull { pkg ->
                val app = input.candidate(pkg) ?: return@mapNotNull null
                val onScreen = foreground[pkg].orEmpty()
                val offScreen = serviceOnly[pkg].orEmpty()
                val hotOn = hot.sumOf { onScreen.overlapMs(it.startMs, it.endMs) }
                val hotOff = hot.sumOf { offScreen.overlapMs(it.startMs, it.endMs) }
                val severity = severityFor(hotOff, thresholds.heatBackgroundMediumMs, thresholds.heatBackgroundHighMs)
                    ?: Severity.LOW.takeIf { hotOn >= thresholds.heatForegroundLowMs }
                    ?: return@mapNotNull null
                val moments = hot.filter { range ->
                    onScreen.overlapMs(range.startMs, range.endMs) > 0 || offScreen.overlapMs(range.startMs, range.endMs) > 0
                }
                app.finding(BehaviorType.HEATS_DEVICE, severity, hotOn + hotOff, moments.map { input.evidence(it.startMs) })
            }
    }

    private fun hotIntervals(input: AnalysisInput): List<TimeRange> = input.vitals
        .sortedBy { it.timestamp }
        .zipWithNext()
        .filter { (a, b) ->
            val gap = b.timestamp - a.timestamp
            gap in 1..thresholds.maxSampleGapMs &&
                !a.isCharging &&
                !b.isCharging &&
                maxOf(a.batteryTemperatureC, b.batteryTemperatureC) >= thresholds.hotBatteryC
        }
        .map { (a, b) -> TimeRange(a.timestamp, b.timestamp) }
}
